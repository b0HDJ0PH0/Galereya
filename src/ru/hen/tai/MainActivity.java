package ru.hen.tai;

import ru.hen.tai.data.*;
import ru.hen.tai.ui.*;
import ru.hen.tai.screens.*;


import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.lang.reflect.Method;
import java.util.*;

public class MainActivity extends Activity implements CatalogModals.Callbacks {
    private ComicRepo repo; private DbStore dbStore; private Map<String, Long> favAddedMap = new HashMap<>();
    private SwipeDeckView deck;
    private List<ComicItem> allComics = new ArrayList<>(), filtered = new ArrayList<>();
    private List<TagItem> allTags = new ArrayList<>();
    private Set<String> selectedTags = new HashSet<>(), favSet = new HashSet<>(), todoSet = new HashSet<>();
    private String curSort = "date_desc", curTagType = "all", curTagSort = "pop", albumQuery = "", tagQuery = "";
    private String favSort = "group", favSubType = "all"; private int curCols = 4, curSubCols = 3;
    private boolean favOnly = false, todoOnly = false, isExternalView = false;

    private EditText albumSearch, tagSearch;
    private TextView favSortBtn, countTv, clearAlbumBtn, clearTagBtn, sortBtn, colsBtn, tagTypeBtn, tagSortBtn;
    private FrameLayout favFilterBtn, todoFilterBtn;
    private UiKit.TablerIconView favIcon, todoIcon;
    private CatalogModals.FlowLayout chipsBox, tagsBox;
    private ScrollView tagsScroll, pathScroll;
    private LinearLayout pathBox, favTabsBar;
    private GridView mainGrid;
    private CatalogAdapter mainAdapter, activeSubAdapter;
    private ComicItem activeSubGroup;
    private List<ComicItem> activeSubChildren;
    private CatScanOverlay catOverlay;
    private CatPeekManager catPeek;
    private ExplorerScreen explorerScreen;
    private AlbumScreen activeAlbum;
    private long lastBackPressMs = 0L;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (getIntent() != null && Intent.ACTION_VIEW.equals(getIntent().getAction()) && getIntent().getData() != null) {
            Intent fwd = new Intent(this, ExternalViewActivity.class);
            fwd.setData(getIntent().getData());
            fwd.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(fwd);
            finish();
            overridePendingTransition(0, 0);
            return;
        } Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            java.io.StringWriter sw = new java.io.StringWriter();
            e.printStackTrace(new java.io.PrintWriter(sw));
            Intent it = new Intent(this, CrashActivity.class);
            it.putExtra("trace", sw.toString());
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(it);
            android.os.Process.killProcess(android.os.Process.myPid());
            System.exit(10);
        }); 
        setTaskDescription(new ActivityManager.TaskDescription("Галерея", null, 0xFF141414));
        if (Build.VERSION.SDK_INT >= 24) {
            try { Method m = StrictMode.class.getMethod("disableDeathOnFileUriExposure"); m.invoke(null); } catch (Exception ignored) {}
        }
        if (Build.VERSION.SDK_INT >= 23) {
            requestPermissions(new String[]{"android.permission.READ_EXTERNAL_STORAGE", "android.permission.WRITE_EXTERNAL_STORAGE"}, 1);
        }
        if (Build.VERSION.SDK_INT >= 21) {
            Window w = getWindow();
            w.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS | WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION);
            w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            w.setStatusBarColor(Color.TRANSPARENT);
            w.setNavigationBarColor(Color.TRANSPARENT);
            w.getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            );
        }
        if (Build.VERSION.SDK_INT >= 28) {
            try {
                WindowManager.LayoutParams lp = getWindow().getAttributes();
                lp.getClass().getField("layoutInDisplayCutoutMode").setInt(lp, 1);
                getWindow().setAttributes(lp);
            } catch (Exception ignored) {}
        }
        CoverLoader.use32Bit = getSharedPreferences("ComicPrefs", MODE_PRIVATE).getBoolean("nj_32bit", true);
        UiKit.applyColorMode(this);
        ThemeManager.init(this);
        repo = new ComicRepo(this); dbStore = new DbStore(this);
        ComicRepo.cleanDir(new File(getCacheDir(), "avif_tmp"));
        SharedPreferences sp = getSharedPreferences("ComicPrefs", MODE_PRIVATE);
        curCols = sp.getInt("nj_cols", 4);
        curSubCols = sp.getInt("nj_sub_cols", 3);
        curSort = normalizeSort(sp.getString("nj_sort", "date_desc")); favSort = sp.getString("nj_fav_sort_v2", "group_fav");
        favSet = repo.getStringSetPref("favorites_json");
        todoSet = repo.getStringSetPref("todo_json");

        deck = new SwipeDeckView(this);
        deck.setBackground(ThemeManager.createPatternBg(this));
        deck.setSwipeCheck(() -> activeAlbum == null || activeAlbum.canSwipeBack());
        deck.setOnPopListener(() -> {
            if (activeAlbum != null) {
                if (isExternalView) { activeAlbum.cleanup(); finish(); overridePendingTransition(0, 0); return; }
                if (activeAlbum.isReaderTop()) activeAlbum.onReaderPopped();
                else { activeAlbum.cleanup(); activeAlbum = null; }
            } else if (activeSubGroup != null && deck.getDepth() <= 1) {
                activeSubGroup = null; activeSubChildren = null; activeSubAdapter = null;
            }
        });
        boolean useLegacy = getSharedPreferences("ComicPrefs", MODE_PRIVATE).getBoolean("use_legacy_catalog", false);
        if (!useLegacy) {
            explorerScreen = new ExplorerScreen(this, repo, deck, this);
            deck.push(explorerScreen.getView(), false);
        } else {
            deck.push(buildMainScreen(), false);
        }
        catPeek = new CatPeekManager(this, deck);
        catPeek.onResume();
        setContentView(deck);
        if (explorerScreen == null) { List<ComicItem> cached = repo.loadCache(); applyLoadedData(cached); }
    }
    private View buildMainScreen() {
        final FrameLayout root = new FrameLayout(this) {
            @Override public boolean dispatchTouchEvent(MotionEvent ev) {
                if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    SwipeDeckView.lastTouchX = ev.getRawX();
                    SwipeDeckView.lastTouchY = ev.getRawY();
                }
                return super.dispatchTouchEvent(ev);
            }
        };
        final LinearLayout topPanel = new LinearLayout(this);
        topPanel.setOrientation(LinearLayout.VERTICAL);
        topPanel.setBackgroundColor(ThemeManager.get().panelBg);
        int p8 = UiKit.dp(this, 8), p5 = UiKit.dp(this, 5);
        topPanel.setPadding(p8, p8 + UiKit.getTopInset(this), p8, p8);

        LinearLayout row1 = new LinearLayout(this); row1.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout searchWrap = new FrameLayout(this);
        albumSearch = makeSearchInput("Поиск папок...", UiKit.dp(this, 54)); makeTapOnlySearch(albumSearch);
        searchWrap.addView(albumSearch, new FrameLayout.LayoutParams(-1, -2));

        clearAlbumBtn = new TextView(this); clearAlbumBtn.setText("✕"); clearAlbumBtn.setPadding(UiKit.dp(this, 10), UiKit.dp(this, 8), UiKit.dp(this, 10), UiKit.dp(this, 8)); clearAlbumBtn.setTextColor(0xFF888888);
        clearAlbumBtn.setTextSize(14f); clearAlbumBtn.setVisibility(View.GONE);
        clearAlbumBtn.setOnClickListener(v -> albumSearch.setText(""));
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_VERTICAL | Gravity.END);
        clp.rightMargin = UiKit.dp(this, 22); searchWrap.addView(clearAlbumBtn, clp);

        countTv = new TextView(this); countTv.setText("0"); countTv.setTextColor(0xFFBBBBBB); countTv.setTextSize(11f);
        countTv.setTypeface(null, Typeface.BOLD);
        FrameLayout.LayoutParams cntLp = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_VERTICAL | Gravity.END);
        cntLp.rightMargin = UiKit.dp(this, 8); searchWrap.addView(countTv, cntLp);

        albumSearch.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence cs, int x, int y, int z) {}
            public void onTextChanged(CharSequence cs, int x, int y, int z) {
                String v = cs.toString(); clearAlbumBtn.setVisibility(v.isEmpty() ? View.GONE : View.VISIBLE);
                countTv.setTextColor(v.length() > 11 ? 0xFF666666 : 0xFFBBBBBB);
                albumQuery = v.trim().toLowerCase(); filterAndRender();
            }
            public void afterTextChanged(Editable e) {}
        });
        row1.addView(searchWrap, new LinearLayout.LayoutParams(0, -2, 1f));

        sortBtn = ddButton(sortLabel(curSort) + " ▾"); sortBtn.setOnClickListener(v -> showSortMenu(v)); row1.addView(sortBtn, marginLeft(p5));
        colsBtn = ddButton(activeCols() + " ▾"); colsBtn.setOnClickListener(v -> showColsMenu(v, false)); row1.addView(colsBtn, marginLeft(p5));

        favSortBtn = new TextView(this);
        favSortBtn.setText(favSortLabel(favSort) + " ▾");
        favSortBtn.setTextColor(0xFFFF8FA3);
        favSortBtn.setTextSize(11.5f);
        favSortBtn.setBackground(UiKit.boxBg(0x26FF4D6D, 0xFFFF4D6D, 1, UiKit.dp(this, 6)));
        favSortBtn.setPadding(UiKit.dp(this, 7), UiKit.dp(this, 6), UiKit.dp(this, 7), UiKit.dp(this, 6));
        favSortBtn.setVisibility(View.GONE);
        favSortBtn.setOnClickListener(v -> showFavSortMenu(v));
        row1.addView(favSortBtn, marginLeft(p5));
        favIcon = new UiKit.TablerIconView(this, UiKit.TablerIconView.HEART);
        favFilterBtn = iconButton(favIcon);
        favFilterBtn.setOnClickListener(v -> { favOnly = !favOnly; updateFilterBtns();
        mainGrid.getViewTreeObserver().addOnScrollChangedListener(this::clearSearchFocus);
        pathScroll.getViewTreeObserver().addOnScrollChangedListener(this::clearSearchFocus);
        mainGrid.getViewTreeObserver().addOnScrollChangedListener(this::clearSearchFocus);
        pathScroll.getViewTreeObserver().addOnScrollChangedListener(this::clearSearchFocus);
        filterAndRender(); });
        row1.addView(favFilterBtn, marginLeft(p5));

        todoIcon = new UiKit.TablerIconView(this, UiKit.TablerIconView.HOURGLASS);
        todoFilterBtn = iconButton(todoIcon);
        todoFilterBtn.setOnClickListener(v -> { todoOnly = !todoOnly; updateFilterBtns(); filterAndRender(); });
        row1.addView(todoFilterBtn, marginLeft(p5));

        FrameLayout refBtn = iconButton(new UiKit.TablerIconView(this, UiKit.TablerIconView.REFRESH));
        refBtn.setOnClickListener(v -> startRescan()); row1.addView(refBtn, marginLeft(p5));

        FrameLayout setBtn = iconButton(new UiKit.TablerIconView(this, UiKit.TablerIconView.SETTINGS));
        setBtn.setOnClickListener(v -> CatalogModals.showSettings(this, repo, allTags, this));
        final Runnable unlockDebug = () -> {
            UiKit.softVibrate(this);
            getSharedPreferences("ComicPrefs", MODE_PRIVATE).edit().putBoolean("debug_unlocked", true).apply();
            UiKit.toast(this, "Меню Дебаг разблокировано в Настройках");
        };
        setBtn.setTag(0x7f090002, Boolean.TRUE);
        setBtn.setOnTouchListener((v, ev) -> {
            int ac = ev.getActionMasked();
            if (ac == MotionEvent.ACTION_DOWN) v.postDelayed(unlockDebug, 2000L);
            else if (ac == MotionEvent.ACTION_UP || ac == MotionEvent.ACTION_CANCEL) v.removeCallbacks(unlockDebug);
            return false;
        }); row1.addView(setBtn, marginLeft(p5));
        topPanel.addView(row1);
        LinearLayout row2 = new LinearLayout(this); row2.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams r2lp = new LinearLayout.LayoutParams(-1, -2); r2lp.topMargin = UiKit.dp(this, 7);

        LinearLayout tagBoxWrap = new LinearLayout(this); tagBoxWrap.setGravity(Gravity.CENTER_VERTICAL);
        tagBoxWrap.setBackground(UiKit.boxBg(0xFF1E1E1E, 0xFF333333, 1, UiKit.dp(this, 6)));
        tagBoxWrap.setPadding(UiKit.dp(this, 6), UiKit.dp(this, 3), UiKit.dp(this, 6), UiKit.dp(this, 3));

        chipsBox = new CatalogModals.FlowLayout(this);
        tagBoxWrap.addView(chipsBox, new LinearLayout.LayoutParams(-2, -2));

        tagSearch = new EditText(this); makeTapOnlySearch(tagSearch); tagSearch.setHint("Поиск тегов..."); tagSearch.setHintTextColor(0xFF777777);
        tagSearch.setTextColor(Color.WHITE); tagSearch.setTextSize(13f); tagSearch.setSingleLine(true); tagSearch.setBackground(null);
        tagSearch.setPadding(UiKit.dp(this, 4), UiKit.dp(this, 4), UiKit.dp(this, 4), UiKit.dp(this, 4));
        tagSearch.setOnFocusChangeListener((v, f) -> tagBoxWrap.setBackground(UiKit.boxBg(0xFF1E1E1E, f ? 0xA6FFD54F : 0xFF333333, 1, UiKit.dp(this, 6))));
        tagBoxWrap.addView(tagSearch, new LinearLayout.LayoutParams(0, -2, 1f));

        clearTagBtn = new TextView(this); clearTagBtn.setText("✕"); clearTagBtn.setPadding(UiKit.dp(this, 10), UiKit.dp(this, 6), UiKit.dp(this, 6), UiKit.dp(this, 6)); clearTagBtn.setTextColor(0xFF888888);
        clearTagBtn.setTextSize(14f); clearTagBtn.setVisibility(View.GONE);
        clearTagBtn.setOnClickListener(v -> tagSearch.setText("")); tagBoxWrap.addView(clearTagBtn);

        tagSearch.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence cs, int x, int y, int z) {}
            public void onTextChanged(CharSequence cs, int x, int y, int z) {
                clearTagBtn.setVisibility(cs.length() > 0 ? View.VISIBLE : View.GONE);
                tagQuery = cs.toString().trim().toLowerCase(); renderTagsCloud();
            }
            public void afterTextChanged(Editable e) {}
        });
        row2.addView(tagBoxWrap, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView resetBtn = ddButton("Сбросить");
        resetBtn.setOnClickListener(v -> {
            selectedTags.clear(); favOnly = false; todoOnly = false; curTagType = "all";
            updateFilterBtns(); updateTagTypeBtn(); tagSearch.setText(""); renderTagsCloud(); filterAndRender();
        });
        row2.addView(resetBtn, marginLeft(p5));

        tagTypeBtn = ddButton("Все(0) ▾"); tagTypeBtn.setOnClickListener(v -> showTagTypeMenu(v)); row2.addView(tagTypeBtn, marginLeft(p5));
        tagSortBtn = ddButton("Популярные ▾"); tagSortBtn.setOnClickListener(v -> showTagSortMenu(v)); row2.addView(tagSortBtn, marginLeft(p5));
        topPanel.addView(row2, r2lp);

        tagsScroll = new ScrollView(this);
        tagsScroll.setBackground(UiKit.boxBg(0xE61A1A1A, 0xFF282828, 1, UiKit.dp(this, 6)));
        tagsScroll.setPadding(UiKit.dp(this, 6), UiKit.dp(this, 6), UiKit.dp(this, 6), UiKit.dp(this, 6));
        tagsBox = new CatalogModals.FlowLayout(this);
        tagsScroll.addView(tagsBox);
        LinearLayout.LayoutParams tslp = new LinearLayout.LayoutParams(-1, UiKit.dp(this, 145));
        tslp.topMargin = UiKit.dp(this, 7);
        topPanel.addView(tagsScroll, tslp);

        mainGrid = makeGridView(activeCols()); mainGrid.setClipToPadding(false);
        mainAdapter = new CatalogAdapter(filtered, activeCols()); mainGrid.setAdapter(mainAdapter);
        attachGridClicks(mainGrid, filtered);
        root.addView(mainGrid, new FrameLayout.LayoutParams(-1, -1));

        pathScroll = new ScrollView(this); pathScroll.setClipToPadding(false); pathScroll.setVisibility(View.GONE);
        pathBox = new LinearLayout(this); pathBox.setOrientation(LinearLayout.VERTICAL);
        pathScroll.addView(pathBox, new FrameLayout.LayoutParams(-1, -2));
        root.addView(pathScroll, new FrameLayout.LayoutParams(-1, -1));

        root.addView(topPanel, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

        final Runnable layoutSync = () -> {
            int h = topPanel.getHeight();
            if (h > 0) {
                int padTop = h + 2;
                if (mainGrid.getPaddingTop() != padTop) {
                    boolean atTop = mainGrid.getFirstVisiblePosition() == 0;
                    mainGrid.setPadding(UiKit.dp(this, 1), padTop, UiKit.dp(this, 1), UiKit.dp(this, 4) + UiKit.getBottomInset(this));
                    if (atTop) mainGrid.setSelection(0);
                }
                if (pathScroll.getPaddingTop() != padTop) pathScroll.setPadding(0, padTop, 0, UiKit.dp(this, 4) + UiKit.getBottomInset(this));
            }
        };
        topPanel.post(layoutSync);
        topPanel.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> layoutSync.run());

        mainGrid.getViewTreeObserver().addOnScrollChangedListener(() -> {
            if (mainGrid.getVisibility() != View.VISIBLE) return; clearSearchFocus();
            int h = topPanel.getHeight(); if (h <= 0) return;
            if (mainGrid.getCount() == 0) topPanel.setTranslationY(0f);
            else if (mainGrid.getFirstVisiblePosition() > 0 || mainGrid.getChildCount() == 0) topPanel.setTranslationY(-h - 4);
            else topPanel.setTranslationY(Math.min(0, mainGrid.getChildAt(0).getTop() - (h + 2)));
        });
        pathScroll.getViewTreeObserver().addOnScrollChangedListener(() -> { if (pathScroll.getVisibility() == View.VISIBLE) { clearSearchFocus(); topPanel.setTranslationY(-pathScroll.getScrollY()); } });

        updateFilterBtns();
        int topH1 = UiKit.dp(this, 195) + UiKit.getTopInset(this);
        int botH1 = UiKit.getBottomInset(this) + UiKit.dp(this, 6);
        UiKit.attachFastScrollHandle(mainGrid, root, topH1, botH1, (target, tot) -> mainGrid.setSelection(target));
        UiKit.attachFastScrollHandle(pathScroll, root, topH1, botH1);
        UiKit.applyGlobalPressAnim(root);
        return root;
    }

    private boolean isLand() { return getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE; }
    private int activeCols() { return isLand() ? getSharedPreferences("ComicPrefs", MODE_PRIVATE).getInt("nj_cols_land", 7) : curCols; }
    private int activeSubCols() { return isLand() ? getSharedPreferences("ComicPrefs", MODE_PRIVATE).getInt("nj_sub_cols_land", 5) : curSubCols; }
    private int screenW() { return (deck != null && deck.getWidth() > 0) ? deck.getWidth() : getResources().getDisplayMetrics().widthPixels; }

    private void startRescan() {
        if (catOverlay != null) { catOverlay.stop(); deck.removeView(catOverlay); }
        catOverlay = new CatScanOverlay(this);
        deck.addView(catOverlay, new FrameLayout.LayoutParams(-1, -1));
        repo.scanAsync(new ComicRepo.ScanListener() {
            public void onProgress(final int c) { runOnUiThread(() -> { if (catOverlay != null) catOverlay.setCount(c); }); }
            public void onComplete(final List<ComicItem> items) {
                runOnUiThread(() -> {
                    applyLoadedData(items);
                    if (catOverlay != null) {
                        if (items.isEmpty()) {
                            final CatScanOverlay ov = catOverlay;
                            catOverlay = null;
                            ov.showEmpty();
                            ov.postDelayed(() -> { ov.stop(); deck.removeView(ov); }, 1500);
                        } else {
                            catOverlay.stop(); deck.removeView(catOverlay); catOverlay = null;
                        }
                    }
                });
            }
        });
    }

    private void applyLoadedData(List<ComicItem> items) {
        allComics.clear(); allComics.addAll(items);
        Map<String, Integer> cnts = new HashMap<>(); Map<String, String> types = new HashMap<>();
        for (ComicItem c : allComics) {
            if (c.isGroup) continue;
            for (String raw : c.tags) { TagItem pt = TagItem.parse(raw); cnts.put(pt.raw, (cnts.containsKey(pt.raw) ? cnts.get(pt.raw) : 0) + 1); types.put(pt.raw, pt.type); }
        }
        allTags.clear();
        for (String k : cnts.keySet()) allTags.add(new TagItem(k, types.get(k), TagItem.parse(k).name, cnts.get(k)));
        updateTagTypeBtn(); renderTagsCloud(); filterAndRender();
        if (activeSubGroup != null && activeSubChildren != null && activeSubAdapter != null) {
            activeSubChildren.clear();
            for (ComicItem c : allComics) if (activeSubGroup.path.equals(c.parentPath)) activeSubChildren.add(c);
            Collections.sort(activeSubChildren, (a, b) -> a.isGroup != b.isGroup ? (a.isGroup ? -1 : 1) : a.folder.compareToIgnoreCase(b.folder));
            activeSubAdapter.notifyDataSetChanged();
        }
    }

    private void renderTagsCloud() {
        chipsBox.removeAllViews();
        for (final String raw : new ArrayList<>(selectedTags)) {
            TagItem pt = TagItem.parse(raw);
            LinearLayout ch = new LinearLayout(this); ch.setGravity(Gravity.CENTER_VERTICAL); ch.setBackground(UiKit.boxBg(ThemeManager.get().accent, ThemeManager.get().accent, 1, UiKit.dp(this, 14))); TextView ct = new TextView(this); ct.setText(pt.name); ct.setTextColor(Color.BLACK); ct.setTextSize(11f); ct.setTypeface(null, Typeface.BOLD); ct.setPadding(UiKit.dp(this, 8), UiKit.dp(this, 3), UiKit.dp(this, 2), UiKit.dp(this, 3)); TextView cx = new TextView(this); cx.setText("✕"); cx.setTextColor(0xFF333333); cx.setTextSize(11f); cx.setTypeface(null, Typeface.BOLD); cx.setPadding(UiKit.dp(this, 6), UiKit.dp(this, 3), UiKit.dp(this, 8), UiKit.dp(this, 3)); ch.addView(ct); ch.addView(cx); ch.setOnClickListener(v -> { selectedTags.remove(raw); renderTagsCloud(); filterAndRender(); });
            UiKit.attachPressAnim(ch);
            chipsBox.addView(ch);
        }
        tagSearch.setHint(selectedTags.isEmpty() ? "Поиск тегов..." : "+ тег...");

        tagsBox.removeAllViews();
        List<TagItem> vis = new ArrayList<>();
        for (TagItem t : allTags) if (("all".equals(curTagType) || curTagType.equals(t.type)) && (tagQuery.isEmpty() || t.name.toLowerCase().contains(tagQuery))) vis.add(t);
        Collections.sort(vis, (a, b) -> {
            int ra = "g".equals(a.type) ? 0 : ("p".equals(a.type) ? 1 : 2), rb = "g".equals(b.type) ? 0 : ("p".equals(b.type) ? 1 : 2);
            if ("pop".equals(curTagSort) && b.count != a.count) return b.count - a.count;
            if (ra != rb) return ra - rb;
            return a.name.compareToIgnoreCase(b.name);
        });
        for (final TagItem t : vis) {
            boolean isSel = selectedTags.contains(t.raw);
            String cntStr = " (" + t.count + ")";
            android.text.SpannableString ss = new android.text.SpannableString(t.name + cntStr);
            ss.setSpan(new android.text.style.ForegroundColorSpan(isSel ? 0xFF333333 : 0xFF8E8E93), t.name.length(), ss.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            TextView sp = CatalogModals.tagChip(this, "", t.type, isSel, false);
            sp.setText(ss);
            sp.setOnClickListener(v -> { if (selectedTags.contains(t.raw)) selectedTags.remove(t.raw); else selectedTags.add(t.raw); renderTagsCloud(); filterAndRender(); });
            tagsBox.addView(sp);
        }
        tagsScroll.setVisibility(vis.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void renderFavTabs(int cGrp, int cFld, int cPic) {
        if (favTabsBar == null) return;
        favTabsBar.setVisibility(favOnly ? View.VISIBLE : View.GONE);
        if (!favOnly) return;
        favTabsBar.removeAllViews();
        String[][] tabs = {{"all", "Все (" + (cGrp + cFld + cPic) + ")"}, {"grp", "Группы (" + cGrp + ")"}, {"fld", "Папки (" + cFld + ")"}, {"pic", "Графика (" + cPic + ")"}};
        for (int i = 0; i < tabs.length; i++) {
            final String k = tabs[i][0];
            boolean act = favSubType.equals(k);
            TextView b = new TextView(this);
            b.setText(tabs[i][1]);
            b.setTextSize(11.5f);
            b.setGravity(Gravity.CENTER);
            b.setTextColor(act ? Color.BLACK : 0xFFDDDDDD);
            if (act) b.setTypeface(null, Typeface.BOLD);
            b.setBackground(UiKit.boxBg(act ? ThemeManager.get().accent : 0xFF1E1E1E, act ? ThemeManager.get().accent : 0xFF444444, 1, UiKit.dp(this, 6)));
            b.setPadding(UiKit.dp(this, 6), UiKit.dp(this, 5), UiKit.dp(this, 6), UiKit.dp(this, 5));
            b.setOnClickListener(v -> { favSubType = k; filterAndRender(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i > 0) lp.leftMargin = UiKit.dp(this, 4);
            favTabsBar.addView(b, lp);
        }
    }
    private void filterAndRender() {
        filtered.clear();
        if (favOnly || todoOnly) {
            pathScroll.setVisibility(View.GONE);
            mainGrid.setVisibility(View.VISIBLE);
            favAddedMap.clear();
            dbStore.syncFromDbs(favSet, todoSet, favAddedMap);
            List<ComicItem> fGrp = new ArrayList<>(), fFld = new ArrayList<>(), fPic = new ArrayList<>();
            for (ComicItem c : allComics) {
                if (!(favOnly && favSet.contains(c.path)) && !(todoOnly && todoSet.contains(c.path))) continue;
                if (!albumQuery.isEmpty() && !c.folder.toLowerCase().contains(albumQuery)) continue;
                if (!selectedTags.isEmpty() && (c.isGroup || !c.tags.containsAll(selectedTags))) continue;
                if (c.isGroup) fGrp.add(c); else fFld.add(c);
            }
            if (favOnly && selectedTags.isEmpty()) {
                for (DbStore.FavPic fp : dbStore.getAllFavPics()) {
                    if (!albumQuery.isEmpty() && !fp.fileName.toLowerCase().contains(albumQuery)) continue;
                    ComicItem pi = new ComicItem();
                    pi.folder = fp.fileName; pi.path = fp.uniqueKey(); pi.parentPath = fp.absPath;
                    pi.orig = fp.entryName != null ? fp.entryName : ("file://" + fp.absPath);
                    pi.cover = fp.entryName != null ? ("cbz://" + fp.absPath + "::" + fp.entryName) : ("file://" + fp.absPath); pi.orig = pi.cover;
                    pi.isCbz = false; pi.mtime = fp.mtime; pi.fileMtime = fp.mtime;
                    pi.sepBefore = true;
                    fPic.add(pi);
                }
            }
            renderFavTabs(fGrp.size(), fFld.size(), fPic.size());
            Comparator<ComicItem> cmp = "date_asc_fav".equals(favSort)
                ? (a, b) -> Long.compare(a.sepBefore ? a.mtime : (favAddedMap.containsKey(a.path) ? favAddedMap.get(a.path) : a.mtime), b.sepBefore ? b.mtime : (favAddedMap.containsKey(b.path) ? favAddedMap.get(b.path) : b.mtime))
                : ("name_asc_fav".equals(favSort) ? (a, b) -> a.folder.compareToIgnoreCase(b.folder)
                : ("name_desc_fav".equals(favSort) ? (a, b) -> b.folder.compareToIgnoreCase(a.folder)
                : (a, b) -> Long.compare(b.sepBefore ? b.mtime : (favAddedMap.containsKey(b.path) ? favAddedMap.get(b.path) : b.mtime), a.sepBefore ? a.mtime : (favAddedMap.containsKey(a.path) ? favAddedMap.get(a.path) : a.mtime))));
            if ("group_fav".equals(favSort) && "all".equals(favSubType)) {
                Collections.sort(fGrp, cmp); Collections.sort(fFld, cmp); Collections.sort(fPic, cmp);
                filtered.addAll(fGrp); filtered.addAll(fFld); filtered.addAll(fPic);
                countTv.setText(String.valueOf(filtered.size()));
                mainGrid.setVisibility(View.GONE);
                pathScroll.setVisibility(View.VISIBLE);
                pathBox.removeAllViews();
                List<List<ComicItem>> blocks = new ArrayList<>();
                if (!fGrp.isEmpty()) blocks.add(fGrp);
                if (!fFld.isEmpty()) blocks.add(fFld);
                if (!fPic.isEmpty()) blocks.add(fPic);
                for (int bi = 0; bi < blocks.size(); bi++) {
                    if (bi > 0) pathBox.addView(new View(this), new LinearLayout.LayoutParams(-1, UiKit.dp(this, 14)));
                    pathBox.addView(buildStaticGrid(blocks.get(bi)));
                }
            } else {
                if ("all".equals(favSubType) || "grp".equals(favSubType)) filtered.addAll(fGrp);
                if ("all".equals(favSubType) || "fld".equals(favSubType)) filtered.addAll(fFld);
                if ("all".equals(favSubType) || "pic".equals(favSubType)) filtered.addAll(fPic);
                if ("rnd_fav".equals(favSort)) Collections.shuffle(filtered);
                else Collections.sort(filtered, cmp);
                countTv.setText(String.valueOf(filtered.size()));
                pathScroll.setVisibility(View.GONE);
                mainGrid.setVisibility(View.VISIBLE);
                mainAdapter.notifyDataSetChanged();
                mainGrid.setSelection(0);
            }
            return;
        }
        if (favTabsBar != null) favTabsBar.setVisibility(View.GONE);
        if ("path".equals(curSort) && selectedTags.isEmpty() && !favOnly && !todoOnly && albumQuery.isEmpty()) {
            List<ComicItem> groups = new ArrayList<>(), direct = new ArrayList<>();
            for (ComicItem c : allComics) if (c.isRootChild) { if (c.isGroup) groups.add(c); else direct.add(c); }
            Collections.sort(groups, (a, b) -> a.folder.compareToIgnoreCase(b.folder));
            Collections.sort(direct, (a, b) -> a.folder.compareToIgnoreCase(b.folder));
            filtered.addAll(groups); filtered.addAll(direct);
            countTv.setText(String.valueOf(filtered.size()));
            mainGrid.setVisibility(View.GONE); pathScroll.setVisibility(View.VISIBLE);
            buildPathSplitView(groups, direct); return;
        }
        pathScroll.setVisibility(View.GONE); mainGrid.setVisibility(View.VISIBLE);
        for (ComicItem c : allComics) {
            if (albumQuery.isEmpty() && c.isGroup) continue;
            if (!albumQuery.isEmpty() && !c.folder.toLowerCase().contains(albumQuery)) continue;
            if (!selectedTags.isEmpty() && (c.isGroup || !c.tags.containsAll(selectedTags))) continue;
            filtered.add(c);
        }
        if ("date_desc".equals(curSort)) Collections.sort(filtered, (a, b) -> Long.compare(b.mtime, a.mtime)); else if ("date_asc".equals(curSort)) Collections.sort(filtered, (a, b) -> Long.compare(a.mtime, b.mtime)); else if ("file_desc".equals(curSort)) Collections.sort(filtered, (a, b) -> Long.compare(b.fileMtime, a.fileMtime)); else if ("file_asc".equals(curSort)) Collections.sort(filtered, (a, b) -> Long.compare(a.fileMtime, b.fileMtime)); else if ("name_desc".equals(curSort)) Collections.sort(filtered, (a, b) -> b.folder.compareToIgnoreCase(a.folder)); else if ("rnd".equals(curSort)) Collections.shuffle(filtered); else Collections.sort(filtered, (a, b) -> a.folder.compareToIgnoreCase(b.folder));
        countTv.setText(String.valueOf(filtered.size()));
        mainAdapter.notifyDataSetChanged();
        mainGrid.setSelection(0);
    }

    private void buildPathSplitView(List<ComicItem> groups, List<ComicItem> direct) {
        pathBox.removeAllViews();
        if (!groups.isEmpty()) pathBox.addView(buildStaticGrid(groups));
        if (!groups.isEmpty() && !direct.isEmpty()) pathBox.addView(new View(this), new LinearLayout.LayoutParams(-1, UiKit.dp(this, 14)));
        if (!direct.isEmpty()) pathBox.addView(buildStaticGrid(direct));
    }

    private LinearLayout buildStaticGrid(List<ComicItem> items) {
        LinearLayout col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL);
        int cols = activeCols(), sw = screenW(), gap = UiKit.dp(this, 1);
        int cw = Math.max(1, (sw - gap * (cols + 1)) / cols), ch = (int)(cw * 1.5f); boolean hlOld = getSharedPreferences("ComicPrefs", MODE_PRIVATE).getBoolean("explorer_highlight_folders", false);
        for (int i = 0; i < items.size(); i += cols) {
            LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setPadding(gap, 0, gap, gap);
            for (int c = 0; c < cols; c++) {
                int idx = i + c; if (idx >= items.size()) break;
                final ComicItem it = items.get(idx); TileView tv = new TileView(this); tv.setTag(it.path);
                tv.bind(it, it.sepBefore || favSet.contains(it.path), todoSet.contains(it.path));
                tv.setOnClickListener(v -> { if (it.isGroup) openSubFolderScreen(it); else onOpenItem(it); });
                tv.setOnLongClickListener(v -> {
                    UiKit.softVibrate(this);
                    CatalogModals.showTileCtxMenu(this, v, it, repo, favSet, todoSet, allTags, selectedTags, this); return true;
                });
                int itemH = (it.isGroup && !hlOld) ? cw : ch; LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(cw, itemH); if (c > 0) lp.leftMargin = gap;
                row.addView(tv, lp);
            }
            col.addView(row);
        }
        return col;
    }
    private void openSubFolderScreen(final ComicItem grp) {
        FrameLayout subRoot = new FrameLayout(this);
        final List<ComicItem> children = new ArrayList<>();
        for (ComicItem c : allComics) if (grp.path.equals(c.parentPath)) children.add(c);
        Collections.sort(children, (a, b) -> a.isGroup != b.isGroup ? (a.isGroup ? -1 : 1) : a.folder.compareToIgnoreCase(b.folder));

        final GridView subGrid = makeGridView(activeSubCols());
        int topIn = UiKit.getTopInset(this), hh = UiKit.dp(this, 46) + topIn;
        subGrid.setPadding(UiKit.dp(this, 1), hh, UiKit.dp(this, 1), UiKit.dp(this, 4) + UiKit.getBottomInset(this));
        subGrid.setClipToPadding(false);
        final CatalogAdapter subAdp = new CatalogAdapter(children, activeSubCols());
        activeSubGroup = grp; activeSubChildren = children; activeSubAdapter = subAdp;
        subGrid.setAdapter(subAdp);
        attachGridClicks(subGrid, children);
        subRoot.addView(subGrid, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout hdr = new LinearLayout(this); hdr.setGravity(Gravity.CENTER_VERTICAL);
        hdr.setBackgroundColor(ThemeManager.get().panelBg); hdr.setPadding(UiKit.dp(this, 8), UiKit.getTopInset(this), UiKit.dp(this, 8), 0);
        UiKit.TablerIconView backIc = new UiKit.TablerIconView(this, UiKit.TablerIconView.BACK);
        backIc.setState(Color.WHITE, false, false); backIc.setOnClickListener(v -> deck.pop(true));
        hdr.addView(backIc, new LinearLayout.LayoutParams(UiKit.dp(this, 36), UiKit.dp(this, 36)));

        TextView title = new TextView(this); title.setText(grp.folder); title.setTextColor(Color.WHITE);
        title.setTextSize(14f); title.setSingleLine(true); title.setEllipsize(TextUtils.TruncateAt.END);
        hdr.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));

        final TextView scBtn = ddButton(activeSubCols() + " ▾");
        scBtn.setOnClickListener(v -> {
            PopupWindow pw = new PopupWindow(this); LinearLayout box = makePopupBox();
            for (int c = 3; c <= 6; c++) {
                final int val = c; TextView it = popupItem(val + " в ряд", val == curSubCols);
                it.setOnClickListener(iv -> {
                    pw.dismiss(); curSubCols = val; scBtn.setText(val + " ▾");
                    getSharedPreferences("ComicPrefs", MODE_PRIVATE).edit().putInt("nj_sub_cols", val).apply();
                    subGrid.setNumColumns(val); subAdp.setCols(val);
                });
                box.addView(it);
            }
            showPopup(pw, box, scBtn);
        });
        hdr.addView(scBtn, marginLeft(UiKit.dp(this, 6)));

        TextView cnt = new TextView(this); cnt.setText(String.valueOf(children.size()));
        cnt.setTextColor(0xFFBBBBBB); cnt.setTextSize(12f); cnt.setPadding(UiKit.dp(this, 8), 0, UiKit.dp(this, 4), 0);
        hdr.addView(cnt);
        subRoot.addView(hdr, new FrameLayout.LayoutParams(-1, hh));
        attachSubScrollHide(subGrid, hdr);
        UiKit.attachFastScrollHandle(subGrid, subRoot, hh + UiKit.dp(this, 4), UiKit.getBottomInset(this) + UiKit.dp(this, 6), (target, tot) -> subGrid.setSelection(target)); UiKit.applyGlobalPressAnim(subRoot); deck.push(subRoot, true);
    }

    private void attachGridClicks(final GridView gv, final List<ComicItem> list) {
        gv.setOnItemClickListener((p, v, pos, id) -> {
            if (pos < 0 || pos >= list.size()) return;
            ComicItem it = list.get(pos);
            if (it.isGroup) openSubFolderScreen(it); else onOpenItem(it);
        });
        gv.setOnItemLongClickListener((p, v, pos, id) -> {
            if (pos < 0 || pos >= list.size()) return true;
            UiKit.softVibrate(this);
            CatalogModals.showTileCtxMenu(this, v, list.get(pos), repo, favSet, todoSet, allTags, selectedTags, this);
            return true;
        });
    }

    private void attachSubScrollHide(final GridView gv, final View hdr) {
        final boolean[] hidden = {false};
        gv.setOnTouchListener(new View.OnTouchListener() {
            float lastY = 0f;
            public boolean onTouch(View view, MotionEvent ev) {
                if (ev.getPointerCount() > 1) return false;
                if (!gv.canScrollVertically(1) && !gv.canScrollVertically(-1)) {
                    if (hidden[0]) { hidden[0] = false; hdr.animate().translationY(0f).setDuration(150).start(); }
                    return false;
                }
                int a = ev.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) lastY = ev.getY();
                else if (a == MotionEvent.ACTION_MOVE) {
                if (Math.abs(ev.getY() - lastY) > UiKit.dp(MainActivity.this, 8)) clearSearchFocus();
                    float dy = ev.getY() - lastY;
                    if (dy < -UiKit.dp(MainActivity.this, 12) && !hidden[0]) { hidden[0] = true; hdr.animate().translationY(-hdr.getHeight()).setDuration(180).start(); }
                    else if (dy > UiKit.dp(MainActivity.this, 12) && hidden[0]) { hidden[0] = false; hdr.animate().translationY(0f).setDuration(180).start(); }
                    lastY = ev.getY();
                }
                return false;
            }
        });
    }
        public void attachExternalAlbum(AlbumScreen alb) {
        if (activeAlbum != null) activeAlbum.cleanup();
        activeAlbum = alb;
    }
    @Override public void onOpenItem(ComicItem item) {
        if (activeAlbum != null) { activeAlbum.cleanup(); activeAlbum = null; }
        if (item.sepBefore) {
            File target = new File(item.parentPath);
            boolean isCbzFile = target.isFile() && target.getName().toLowerCase().endsWith(".cbz"); String albPath = isCbzFile ? target.getAbsolutePath() : (target.getParentFile() != null ? target.getParentFile().getAbsolutePath() : item.parentPath);
            String albTitle = new File(albPath).getName();
            activeAlbum = new AlbumScreen(this, repo, deck, albPath, albTitle, item.folder, favSet, this::onDataChanged);
            activeAlbum.open(true);
            return;
        }
        activeAlbum = new AlbumScreen(this, repo, deck, item.path, item.folder, null, favSet, this::onDataChanged);
        activeAlbum.open(true);
    }
    @Override public void onDataChanged() { applyLoadedData(repo.loadCache()); if (favOnly) filterAndRender(); }
    @Override public void onBadgesChanged() {
        if ((favOnly || todoOnly) && deck.getDepth() <= 1) { filterAndRender(); return; }
        refreshVisibleBadges(mainGrid);
        refreshVisibleBadges(pathBox);
        if (deck.getDepth() > 1) refreshVisibleBadges((ViewGroup) deck.getChildAt(deck.getChildCount() - 1));
    }
    private void refreshVisibleBadges(ViewGroup vg) {
        if (vg == null) return;
        for (int i = 0; i < vg.getChildCount(); i++) {
            View ch = vg.getChildAt(i);
            if (ch instanceof TileView && ch.getTag() instanceof String) {
                String path = (String) ch.getTag();
                ((TileView) ch).updateBadges(favSet.contains(path), todoSet.contains(path));
            } else if (ch instanceof ViewGroup) refreshVisibleBadges((ViewGroup) ch);
        }
    }
    @Override public void onThemeChanged() { recreate(); }
    @Override public void onSelectSingleTag(String raw) {
        while (deck.getDepth() > 1) deck.pop(false);
        selectedTags.clear(); selectedTags.add(raw); renderTagsCloud(); filterAndRender(); mainGrid.setSelection(0);
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        deck.postDelayed(() -> { if (explorerScreen != null) { explorerScreen.onConfigChanged(); if (activeAlbum != null) activeAlbum.onConfigChanged(); return; }
            int cols = activeCols();
            if (colsBtn != null) colsBtn.setText(cols + " ▾");
            if (mainGrid != null) mainGrid.setNumColumns(cols);
            if (mainAdapter != null) mainAdapter.setCols(cols);
            if ("path".equals(curSort) || (favOnly && "group_fav".equals(favSort))) filterAndRender();
            if (activeSubAdapter != null) activeSubAdapter.setCols(activeSubCols()); if (activeAlbum != null) activeAlbum.onConfigChanged();
        }, 60);
    }

    @Override protected void onStop() { super.onStop(); AlbumScreen.clearStickyBright(this); }
    @Override public void onBackPressed() {
        if (isExternalView) { finish(); overridePendingTransition(0, 0); return; }
        if (deck.pop(true)) return;
        if (explorerScreen != null && explorerScreen.handleBack()) return;
        long now = android.os.SystemClock.uptimeMillis();
        if (now - lastBackPressMs < 2000L) super.onBackPressed();
        else { lastBackPressMs = now; Toast.makeText(this, "Нажмите ещё раз для выхода", Toast.LENGTH_SHORT).show(); }
    }
    
    private File resolveUriFile(android.net.Uri u) {
        try {
            if ("file".equalsIgnoreCase(u.getScheme()) && u.getPath() != null) return new File(u.getPath());
            android.database.Cursor c = getContentResolver().query(u, new String[]{"_data"}, null, null, null);
            if (c != null) { try { if (c.moveToFirst()) { String d = c.getString(0); if (d != null && new File(d).exists()) return new File(d); } } finally { c.close(); } }
            String p = android.net.Uri.decode(u.toString()); int idx = p.indexOf("/storage/");
            if (idx != -1 && new File(p.substring(idx)).exists()) return new File(p.substring(idx));
            String up = u.getPath();
            if (up != null) {
                if (up.startsWith("/external_files/")) { File f = new File("/storage/emulated/0/" + up.substring(16)); if (f.exists()) return f; }
                if (up.startsWith("/root/")) { File f = new File(up.substring(6)); if (f.exists()) return f; }
                int s2 = up.indexOf("/storage/"); if (s2 != -1 && new File(up.substring(s2)).exists()) return new File(up.substring(s2));
            }
        } catch (Exception ignored) {}
        return null;
    }
    private GridView makeGridView(int cols) {
        GridView gv = new GridView(this); gv.setNumColumns(cols);
        gv.setHorizontalSpacing(UiKit.dp(this, 1)); gv.setVerticalSpacing(UiKit.dp(this, 1));
        gv.setPadding(UiKit.dp(this, 1), UiKit.dp(this, 1), UiKit.dp(this, 1), UiKit.dp(this, 2));
        gv.setBackgroundColor(Color.TRANSPARENT); gv.setCacheColorHint(Color.TRANSPARENT); gv.setSelector(new ColorDrawable(Color.TRANSPARENT)); return gv;
    }
    private EditText makeSearchInput(String hint, int padR) {
        final EditText e = new EditText(this); e.setHint(hint); e.setHintTextColor(0xFF777777); e.setTextColor(Color.WHITE); e.setTextSize(13f); e.setSingleLine(true);
        e.setBackground(UiKit.boxBg(0xFF1E1E1E, 0xFF333333, 1, UiKit.dp(this, 6)));
        e.setPadding(UiKit.dp(this, 8), UiKit.dp(this, 6), padR, UiKit.dp(this, 6));
        e.setOnFocusChangeListener((v, f) -> e.setBackground(UiKit.boxBg(0xFF1E1E1E, f ? 0xA6FFD54F : 0xFF333333, 1, UiKit.dp(this, 6))));
        return e;
    }
    private TextView ddButton(String t) {
        TextView b = new TextView(this); b.setText(t); b.setTextColor(0xFFDDDDDD); b.setTextSize(12f);
        b.setBackground(UiKit.boxBg(0xFF1E1E1E, 0xFF444444, 1, UiKit.dp(this, 6)));
        b.setPadding(UiKit.dp(this, 8), UiKit.dp(this, 6), UiKit.dp(this, 8), UiKit.dp(this, 6)); return b;
    }
    private FrameLayout iconButton(UiKit.TablerIconView ic) {
        FrameLayout f = new FrameLayout(this); f.setBackground(UiKit.boxBg(0xFF1E1E1E, 0xFF444444, 1, UiKit.dp(this, 6)));
        int p = UiKit.dp(this, 6), sz = UiKit.dp(this, 16); f.setPadding(p, p, p, p); f.addView(ic, new FrameLayout.LayoutParams(sz, sz, Gravity.CENTER)); return f;
    }
    private LinearLayout.LayoutParams marginLeft(int m) { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.leftMargin = m; return lp; }
        

        private void clearSearchFocus() {
        android.view.View[] fields = {albumSearch, tagSearch, getCurrentFocus()};
        android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        for (android.view.View f : fields) {
            if (f instanceof android.widget.EditText) {
                if (f.hasFocus()) f.clearFocus();
                f.setFocusable(false);
                f.setFocusableInTouchMode(false);
                if (imm != null) imm.hideSoftInputFromWindow(f.getWindowToken(), 0);
            }
        }
    }

    private void makeTapOnlySearch(final android.widget.EditText et) { et.setTag(0x7f090002, Boolean.TRUE); et.setFocusable(false);
        et.setFocusableInTouchMode(false);
        et.setOnTouchListener((v, ev) -> {
            if (ev.getActionMasked() == MotionEvent.ACTION_UP) {
                v.setFocusable(true);
                v.setFocusableInTouchMode(true);
                v.requestFocus();
                android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                if (imm != null) imm.showSoftInput(v, 0);
            }
            return false;
        });
    }

    private void updateFilterBtns() {
        favFilterBtn.setBackground(UiKit.boxBg(favOnly ? 0x26FF4D6D : 0xFF1E1E1E, favOnly ? 0xFFFF4D6D : 0xFF444444, 1, UiKit.dp(this, 6)));
        favIcon.setState(favOnly ? 0xFFFF4D6D : 0xFFDDDDDD, false, false);
        if (favSortBtn != null) {
            if (favOnly && favSortBtn.getVisibility() != View.VISIBLE) {
                favSortBtn.setVisibility(View.VISIBLE);
                favSortBtn.setAlpha(0f); favSortBtn.setTranslationX(UiKit.dp(this, 18));
                favSortBtn.animate().alpha(1f).translationX(0f).setDuration(180).start();
            } else if (!favOnly && favSortBtn.getVisibility() == View.VISIBLE) {
                favSortBtn.animate().alpha(0f).translationX(UiKit.dp(this, 18)).setDuration(140).withEndAction(() -> {
                    if (!favOnly) favSortBtn.setVisibility(View.GONE);
                }).start();
            }
        }
        todoFilterBtn.setBackground(UiKit.boxBg(todoOnly ? 0x26FF1744 : 0xFF1E1E1E, todoOnly ? 0xFFFF1744 : 0xFF444444, 1, UiKit.dp(this, 6)));
        todoIcon.setState(todoOnly ? 0xFFFF1744 : 0xFFDDDDDD, false, false);
    }
    private void updateTagTypeBtn() {
        String l = "g".equals(curTagType) ? "Жанр" : ("p".equals(curTagType) ? "Художник" : ("w".equals(curTagType) ? "Автор" : "Все"));
        int c = 0; for (TagItem t : allTags) if ("all".equals(curTagType) || curTagType.equals(t.type)) c++;
        tagTypeBtn.setText(l + "(" + c + ") ▾");
    }
    private String favSortLabel(String s) {
        if ("date_desc_fav".equals(s)) return "По дате 🔻";
        if ("date_asc_fav".equals(s)) return "По дате 🔺";
        if ("name_asc_fav".equals(s)) return "По имени 🔺";
        if ("name_desc_fav".equals(s)) return "По имени 🔻";
        if ("rnd_fav".equals(s)) return "Рандом";
        return "По группе";
    }
    private void showFavSortMenu(View anchor) {
        PopupWindow pw = new PopupWindow(this); LinearLayout box = makePopupBox();
        String[][] opts = {{"group_fav", "По группе"}, {"date_fav", "По дате"}, {"name_fav", "По имени"}, {"rnd_fav", "Рандом"}};
        for (final String[] o : opts) {
            final String key = o[0];
            boolean act = favSort.equals(key) || ("date_fav".equals(key) && favSort.startsWith("date_")) || ("name_fav".equals(key) && favSort.startsWith("name_"));
            String lbl = o[1];
            if ("date_fav".equals(key) || "name_fav".equals(key)) {
                boolean asc = favSort.contains("_asc_fav");
                lbl += act ? (asc ? " 🔺" : " 🔻") : ("name_fav".equals(key) ? " 🔺" : " 🔻");
            }
            TextView tv = popupItem(lbl, act);
            tv.setOnClickListener(v -> {
                pw.dismiss();
                if ("group_fav".equals(key) || "rnd_fav".equals(key)) favSort = key;
                else if ("date_fav".equals(key)) favSort = "date_desc_fav".equals(favSort) ? "date_asc_fav" : "date_desc_fav";
                else if ("name_fav".equals(key)) favSort = "name_asc_fav".equals(favSort) ? "name_desc_fav" : "name_asc_fav";
                favSortBtn.setText(favSortLabel(favSort) + " ▾");
                getSharedPreferences("ComicPrefs", MODE_PRIVATE).edit().putString("nj_fav_sort_v2", favSort).apply();
                filterAndRender();
            });
            box.addView(tv);
        }
        showPopup(pw, box, anchor);
    }
    private String normalizeSort(String s) { if ("new".equals(s)) return "date_desc"; if ("old".equals(s)) return "date_asc"; if ("file".equals(s)) return "file_desc"; if ("az".equals(s)) return "name_asc"; if ("za".equals(s)) return "name_desc"; return s; }
    private String sortLabel(String s) { if ("date_asc".equals(s)) return "По дате 🔺"; if ("file_desc".equals(s)) return "По картинке 🔻"; if ("file_asc".equals(s)) return "По картинке 🔺"; if ("name_asc".equals(s)) return "По имени 🔺"; if ("name_desc".equals(s)) return "По имени 🔻"; if ("rnd".equals(s)) return "Рандом"; if ("path".equals(s)) return "По группе"; return "По дате 🔻"; }
    private void showSortMenu(View anchor) {
        PopupWindow pw = new PopupWindow(this); LinearLayout box = makePopupBox();
        String[][] opts = {{"date", "По дате"}, {"file", "По картинке"}, {"name", "По имени"}, {"rnd", "Рандом"}, {"path", "По группе"}};
        for (final String[] o : opts) {
            final String key = o[0]; boolean act = curSort.equals(key) || curSort.startsWith(key + "_");
            String lbl = o[1];
            if (!"rnd".equals(key) && !"path".equals(key)) { boolean asc = curSort.equals(key + "_asc"); lbl += act ? (asc ? " 🔺" : " 🔻") : ("name".equals(key) ? " 🔺" : " 🔻"); }
            TextView tv = popupItem(lbl, act);
            tv.setOnClickListener(v -> {
                pw.dismiss();
                if ("rnd".equals(key) || "path".equals(key)) curSort = key;
                else if (curSort.equals(key + "_desc")) curSort = key + "_asc";
                else if (curSort.equals(key + "_asc")) curSort = key + "_desc";
                else curSort = key + ("name".equals(key) ? "_asc" : "_desc");
                sortBtn.setText(sortLabel(curSort) + " ▾");
                getSharedPreferences("ComicPrefs", MODE_PRIVATE).edit().putString("nj_sort", curSort).apply();
                filterAndRender();
            });
            box.addView(tv);
        }
        showPopup(pw, box, anchor);
    }
    private void showColsMenu(View anchor, boolean sub) {
        PopupWindow pw = new PopupWindow(this); LinearLayout box = makePopupBox();
        boolean land = isLand();
        int minC = land ? 4 : 3, maxC = land ? 8 : 6, curV = activeCols();
        for (int c = minC; c <= maxC; c++) {
            final int val = c; TextView tv = popupItem(val + " в ряд", val == curV);
            tv.setOnClickListener(v -> {
                pw.dismiss();
                if (land) getSharedPreferences("ComicPrefs", MODE_PRIVATE).edit().putInt("nj_cols_land", val).apply();
                else { curCols = val; getSharedPreferences("ComicPrefs", MODE_PRIVATE).edit().putInt("nj_cols", val).apply(); }
                colsBtn.setText(val + " ▾"); mainGrid.setNumColumns(val); mainAdapter.setCols(val);
                if ("path".equals(curSort) || (favOnly && "group_fav".equals(favSort))) filterAndRender();
            });
            box.addView(tv);
        }
        showPopup(pw, box, anchor);
    }
    private void showTagTypeMenu(View anchor) {
        PopupWindow pw = new PopupWindow(this); LinearLayout box = makePopupBox();
        String[][] opts = {{"all","Все"},{"g","Жанр"},{"p","Художник"},{"w","Автор"}};
        for (final String[] o : opts) {
            int cnt = 0; for (TagItem t : allTags) if ("all".equals(o[0]) || o[0].equals(t.type)) cnt++;
            TextView tv = popupItem(o[1] + " (" + cnt + ")", o[0].equals(curTagType));
            tv.setOnClickListener(v -> { pw.dismiss(); curTagType = o[0]; updateTagTypeBtn(); renderTagsCloud(); });
            box.addView(tv);
        }
        showPopup(pw, box, anchor);
    }
    private void showTagSortMenu(View anchor) {
        PopupWindow pw = new PopupWindow(this); LinearLayout box = makePopupBox();
        String[][] opts = {{"pop","Популярные"},{"alpha","А-Я"}};
        for (final String[] o : opts) {
            TextView tv = popupItem(o[1], o[0].equals(curTagSort));
            tv.setOnClickListener(v -> { pw.dismiss(); curTagSort = o[0]; tagSortBtn.setText(o[1] + " ▾"); renderTagsCloud(); });
            box.addView(tv);
        }
        showPopup(pw, box, anchor);
    }
    private LinearLayout makePopupBox() {
        LinearLayout b = new LinearLayout(this); b.setOrientation(LinearLayout.VERTICAL);
        b.setBackground(UiKit.boxBg(0xFF1E1E1E, 0xFF444444, 1, UiKit.dp(this, 6))); b.setPadding(0, UiKit.dp(this, 4), 0, UiKit.dp(this, 4)); return b;
    }
    private TextView popupItem(String t, boolean act) {
        TextView tv = new TextView(this); tv.setText(t); tv.setTextColor(act ? ThemeManager.get().accent : Color.WHITE); tv.setTextSize(13f);
        if (act) tv.setTypeface(null, Typeface.BOLD); tv.setPadding(UiKit.dp(this, 14), UiKit.dp(this, 9), UiKit.dp(this, 18), UiKit.dp(this, 9)); return tv;
    }
    private void showPopup(PopupWindow pw, View box, View anchor) {
        UiKit.applyGlobalPressAnim(box); pw.setContentView(box); pw.setWidth(-2); pw.setHeight(-2); pw.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        if (Build.VERSION.SDK_INT >= 21) pw.setElevation(UiKit.dp(this, 10)); pw.setOutsideTouchable(true); pw.setFocusable(true); pw.showAsDropDown(anchor, 0, UiKit.dp(this, 4));
    }
    private class CatalogAdapter extends BaseAdapter {
        private final List<ComicItem> data; private int cw, ch;
        CatalogAdapter(List<ComicItem> d, int cols) { data = d; setCols(cols); }
        void setCols(int cols) { int sw = screenW(); cw = Math.max(1, (sw - UiKit.dp(MainActivity.this, cols + 1)) / cols); ch = (int)(cw * 1.5f); notifyDataSetChanged(); }
        public int getCount() { return data.size(); }
        public Object getItem(int i) { return data.get(i); }
        public long getItemId(int i) { return i; }
        public View getView(int pos, View cv, ViewGroup p) {
            TileView tv = (cv instanceof TileView) ? (TileView) cv : new TileView(MainActivity.this);
            ViewGroup.LayoutParams lp = tv.getLayoutParams();
            if (lp == null) tv.setLayoutParams(new AbsListView.LayoutParams(cw, ch));
            else if (lp.width != cw || lp.height != ch) { lp.width = cw; lp.height = ch; tv.setLayoutParams(lp); }
            ComicItem it = data.get(pos); tv.setTag(it.path);
            tv.bind(it, it.sepBefore || favSet.contains(it.path), todoSet.contains(it.path));
            return tv;
        }
    }
}
