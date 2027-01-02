package ru.hen.tai.screens;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.*;
import ru.hen.tai.data.*;
import ru.hen.tai.ui.*;

public class ExplorerScreen {
    private final Activity act;
    private final ComicRepo repo;
    private final SwipeDeckView deck;
    private final CatalogModals.Callbacks callbacks;
    private final FrameLayout root;
    private final LinearLayout headerL1, headerL2, headerL3, searchBar, crumbsBox, contentCol, leftDrawer, rightDrawer, tagsCloudWrap;
    private final HorizontalScrollView crumbsScroll;
    private final ScrollView bodyScroll, leftScroll, rightScroll;
    private final View scrim;
    private final EditText searchInput, tagSearchInput;
    private final TextView selCount2, selCount3, tagGroupBtn, tagSortBtn, colsBtn;
    private final UiKit.TablerIconView l2TagBtn, eyeBtn, viewBtn;

    private String curPath;
    private int gridCols = 3;
    private boolean rootMode = false, listViewMode = false, highlightFolders = false;
    private boolean storageExpanded = true, favExpanded = true;
    private String sortMode = "name_asc", searchQuery = "", tagQuery = "", tagGroup = "all", tagSort = "pop";
    private final List<FastFileEngine.Entry> allEntries = new ArrayList<>();
    private final Set<String> selectedPaths = new LinkedHashSet<>();
    private final Set<String> selectedTags = new LinkedHashSet<>();

    public ExplorerScreen(Activity act, ComicRepo repo, SwipeDeckView deck, CatalogModals.Callbacks callbacks) {
        this.act = act; this.repo = repo; this.deck = deck; this.callbacks = callbacks;
        SharedPreferences sp = act.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE);
        this.curPath = sp.getString("explorer_last_path", Environment.getExternalStorageDirectory().getAbsolutePath());
        if (!new File(curPath).exists()) curPath = Environment.getExternalStorageDirectory().getAbsolutePath();
        this.rootMode = sp.getBoolean("explorer_root_mode", false);
        this.listViewMode = sp.getBoolean("explorer_list_mode", false);
        this.highlightFolders = sp.getBoolean("explorer_highlight_folders", false);
        this.sortMode = sp.getString("explorer_sort", "name_asc");
        this.gridCols = sp.getInt("explorer_cols", 3);

        root = new FrameLayout(act) {
            float sx = 0f, sy = 0f, startTx = 0f;
            int dragMode = 0;
            @Override public boolean onInterceptTouchEvent(MotionEvent ev) {
                if (ev.getPointerCount() > 1) return false;
                int ac = ev.getActionMasked(), edge = UiKit.dp(act, 30), w = getWidth();
                if (ac == MotionEvent.ACTION_DOWN) {
                    sx = ev.getRawX(); sy = ev.getRawY(); dragMode = 0;
                    boolean lVis = leftScroll.getVisibility() == View.VISIBLE, rVis = rightScroll.getVisibility() == View.VISIBLE;
                    if (!lVis && !rVis) dragMode = (sx <= edge) ? 1 : ((sx >= w - edge) ? 2 : 3);
                    else dragMode = lVis ? 1 : 2;
                } else if (ac == MotionEvent.ACTION_MOVE && dragMode != 0) {
                    float dx = ev.getRawX() - sx, dy = ev.getRawY() - sy;
                    if (Math.abs(dx) > UiKit.dp(act, 12) && Math.abs(dx) > Math.abs(dy) * 1.25f) {
                        boolean lVis = leftScroll.getVisibility() == View.VISIBLE, rVis = rightScroll.getVisibility() == View.VISIBLE;
                        if (dragMode == 1 && !lVis && dx > 0) { int dw = leftScroll.getLayoutParams().width; leftScroll.setVisibility(View.VISIBLE); leftScroll.bringToFront(); scrim.setVisibility(View.VISIBLE); startTx = -dw; return true; }
                        if (dragMode == 2 && !rVis && dx < 0) { buildRightDrawer(); int dw = rightScroll.getLayoutParams().width; rightScroll.setVisibility(View.VISIBLE); rightScroll.bringToFront(); scrim.setVisibility(View.VISIBLE); startTx = dw; return true; }
                        if (dragMode == 1 && lVis && dx < 0) { startTx = leftScroll.getTranslationX(); return true; }
                        if (dragMode == 2 && rVis && dx > 0) { startTx = rightScroll.getTranslationX(); return true; }
                        if (dragMode == 3 && !lVis && !rVis && dx > UiKit.dp(act, 24)) return true;
                    }
                }
                return super.onInterceptTouchEvent(ev);
            }
            @Override public boolean onTouchEvent(MotionEvent ev) {
                if (dragMode != 0) {
                    int ac = ev.getActionMasked(); float dx = ev.getRawX() - sx;
                    if (dragMode == 1) {
                        int dw = leftScroll.getLayoutParams().width;
                        if (ac == MotionEvent.ACTION_MOVE) { float tx = Math.max(-dw, Math.min(0f, startTx + dx)); leftScroll.setTranslationX(tx); scrim.setAlpha(1f - Math.abs(tx) / Math.max(1f, dw)); return true; }
                        else if (ac == MotionEvent.ACTION_UP || ac == MotionEvent.ACTION_CANCEL) { float tx = leftScroll.getTranslationX(); dragMode = 0; if ((tx > -dw * 0.85f && dx > 0) || tx > -dw * 0.25f) openLeftDrawer(); else closeDrawers(); return true; }
                    } else if (dragMode == 2) {
                        int dw = rightScroll.getLayoutParams().width;
                        if (ac == MotionEvent.ACTION_MOVE) { float tx = Math.max(0f, Math.min(dw, startTx + dx)); rightScroll.setTranslationX(tx); scrim.setAlpha(1f - Math.abs(tx) / Math.max(1f, dw)); return true; }
                        else if (ac == MotionEvent.ACTION_UP || ac == MotionEvent.ACTION_CANCEL) { float tx = rightScroll.getTranslationX(); dragMode = 0; if ((tx < dw * 0.85f && dx < 0) || tx < dw * 0.25f) openRightDrawer(); else closeDrawers(); return true; }
                    } else if (dragMode == 3 && (ac == MotionEvent.ACTION_UP || ac == MotionEvent.ACTION_CANCEL)) {
                        dragMode = 0; if (ac == MotionEvent.ACTION_UP && dx > UiKit.dp(act, 42)) handleBack(); return true;
                    }
                }
                return super.onTouchEvent(ev);
            }
        };
        root.setBackgroundColor(Color.TRANSPARENT);

        int topIn = UiKit.getTopInset(act), hh = UiKit.dp(act, 46) + topIn;
        FrameLayout headerStack = new FrameLayout(act); headerStack.setBackgroundColor(ThemeManager.get().panelBg);
        headerL1 = makeHeaderRow(topIn);
        headerL2 = makeHeaderRow(topIn); headerL2.setVisibility(View.GONE);
        headerL3 = makeHeaderRow(topIn); headerL3.setVisibility(View.GONE);
        headerStack.addView(headerL1, new FrameLayout.LayoutParams(-1, hh));
        headerStack.addView(headerL2, new FrameLayout.LayoutParams(-1, hh));
        headerStack.addView(headerL3, new FrameLayout.LayoutParams(-1, hh));

        searchBar = new LinearLayout(act); searchBar.setGravity(Gravity.CENTER_VERTICAL); searchBar.setBackgroundColor(ThemeManager.get().panelBg);
        searchBar.setPadding(UiKit.dp(act, 8), UiKit.dp(act, 4), UiKit.dp(act, 8), UiKit.dp(act, 6)); searchBar.setVisibility(View.GONE);
        searchInput = UiKit.input(act, "Поиск в текущей папке...");
        searchInput.setFocusable(false); searchInput.setFocusableInTouchMode(false);
        searchInput.setOnTouchListener((v, ev) -> {
            if (ev.getActionMasked() == MotionEvent.ACTION_UP) {
                v.setFocusable(true); v.setFocusableInTouchMode(true); v.requestFocus();
                ((android.view.inputmethod.InputMethodManager) act.getSystemService(Context.INPUT_METHOD_SERVICE)).showSoftInput(v, 0);
            }
            return false;
        });
        searchInput.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) { searchQuery = s.toString().trim().toLowerCase(); renderEntries(); }
            public void afterTextChanged(Editable e) {}
        });
        searchBar.addView(searchInput, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView closeSearch = UiKit.button(act, "✕", 2);
        closeSearch.setOnClickListener(v -> { searchInput.setText(""); searchQuery = ""; clearSearchFocus(); searchBar.setVisibility(View.GONE); });
        LinearLayout.LayoutParams cslp = new LinearLayout.LayoutParams(-2, -2); cslp.leftMargin = UiKit.dp(act, 6);
        searchBar.addView(closeSearch, cslp);

        crumbsScroll = new HorizontalScrollView(act); crumbsScroll.setHorizontalScrollBarEnabled(false); crumbsScroll.setBackgroundColor(0xD916161A);
        crumbsScroll.setPadding(UiKit.dp(act, 8), UiKit.dp(act, 4), UiKit.dp(act, 8), UiKit.dp(act, 4));
        crumbsBox = new LinearLayout(act); crumbsBox.setGravity(Gravity.CENTER_VERTICAL); crumbsScroll.addView(crumbsBox);

        LinearLayout topCol = new LinearLayout(act); topCol.setOrientation(LinearLayout.VERTICAL);
        topCol.addView(headerStack); topCol.addView(searchBar); topCol.addView(crumbsScroll);

        bodyScroll = new ScrollView(act); bodyScroll.setClipToPadding(false);
        contentCol = new LinearLayout(act); contentCol.setOrientation(LinearLayout.VERTICAL);
        contentCol.setPadding(UiKit.dp(act, 2), hh + UiKit.dp(act, 30), UiKit.dp(act, 2), UiKit.dp(act, 12) + UiKit.getBottomInset(act));
        bodyScroll.addView(contentCol, new FrameLayout.LayoutParams(-1, -2));
        bodyScroll.getViewTreeObserver().addOnScrollChangedListener(this::clearSearchFocus);

        root.addView(bodyScroll, new FrameLayout.LayoutParams(-1, -1));
        root.addView(topCol, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
        UiKit.attachFastScrollHandle(bodyScroll, root, hh + UiKit.dp(act, 32), UiKit.getBottomInset(act) + UiKit.dp(act, 6));

        scrim = new View(act); scrim.setBackgroundColor(0x99000000); scrim.setVisibility(View.GONE); scrim.setOnClickListener(v -> closeDrawers());
        root.addView(scrim, new FrameLayout.LayoutParams(-1, -1));

        int sw = act.getResources().getDisplayMetrics().widthPixels;
        int leftW = (int) (sw * 0.36f), rightW = (int) (sw * 0.50f);

        leftDrawer = new LinearLayout(act); leftDrawer.setOrientation(LinearLayout.VERTICAL);
        leftDrawer.setBackgroundColor(0xFA16161B); leftDrawer.setPadding(UiKit.dp(act, 10), topIn + UiKit.dp(act, 10), UiKit.dp(act, 10), UiKit.dp(act, 12) + UiKit.getBottomInset(act));
        leftScroll = new ScrollView(act); leftScroll.setFillViewport(true); leftScroll.addView(leftDrawer);
        leftScroll.setTranslationX(-leftW); leftScroll.setVisibility(View.GONE);
        root.addView(leftScroll, new FrameLayout.LayoutParams(leftW, -1, Gravity.START));

        rightDrawer = new LinearLayout(act); rightDrawer.setOrientation(LinearLayout.VERTICAL);
        rightDrawer.setBackgroundColor(0xFA16161B); rightDrawer.setPadding(UiKit.dp(act, 10), topIn + UiKit.dp(act, 10), UiKit.dp(act, 10), UiKit.dp(act, 12) + UiKit.getBottomInset(act));
        rightScroll = new ScrollView(act); rightScroll.setFillViewport(true); rightScroll.addView(rightDrawer);
        rightScroll.setTranslationX(rightW); rightScroll.setVisibility(View.GONE);
        root.addView(rightScroll, new FrameLayout.LayoutParams(rightW, -1, Gravity.END));

        tagSearchInput = UiKit.input(act, "Поиск тегов...");
        tagGroupBtn = UiKit.button(act, "Все ▾", 1); tagSortBtn = UiKit.button(act, "Популярные ▾", 1);
        tagsCloudWrap = new LinearLayout(act); tagsCloudWrap.setOrientation(LinearLayout.VERTICAL);
        selCount2 = UiKit.titleText(act, "1"); selCount3 = UiKit.titleText(act, "2");

        colsBtn = new TextView(act); colsBtn.setText(gridCols + " ▾"); colsBtn.setTextColor(0xFFDDDDDD); colsBtn.setTextSize(12f);
        colsBtn.setBackground(UiKit.boxBg(0xFF1E1E1E, 0xFF444444, 1, UiKit.dp(act, 6)));
        colsBtn.setPadding(UiKit.dp(act, 7), UiKit.dp(act, 5), UiKit.dp(act, 7), UiKit.dp(act, 5));

        eyeBtn = makeIconBtn(UiKit.TablerIconView.EYE, "Показать скрытые папки (до выхода)");
        viewBtn = makeIconBtn(UiKit.TablerIconView.VIEW_MODE, "Переключить: Сетка / Список");
        viewBtn.altMode = listViewMode;
        l2TagBtn = makeIconBtn(UiKit.TablerIconView.TAG, "Редактор тегов XML");

        buildHeaders(); buildLeftDrawer(); buildRightDrawer(); navigateTo(curPath, false);
    }

    public View getView() { return root; }
    public void onConfigChanged() { renderEntries(); }

    private LinearLayout makeHeaderRow(int topIn) {
        LinearLayout r = new LinearLayout(act); r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(UiKit.dp(act, 6), topIn, UiKit.dp(act, 6), 0); return r;
    }

    private UiKit.TablerIconView makeIconBtn(int type, final String hint) {
        int bsz = UiKit.dp(act, 35), pad = UiKit.dp(act, 7);
        UiKit.TablerIconView ic = new UiKit.TablerIconView(act, type);
        ic.setLayoutParams(new LinearLayout.LayoutParams(bsz, bsz)); ic.setPadding(pad, pad, pad, pad);
        ic.setState(0xFFDDDDDD, false, false);
        ic.setOnLongClickListener(v -> { UiKit.softVibrate(act); UiKit.toast(act, hint); return true; });
        return ic;
    }

    private void buildHeaders() {
        UiKit.TablerIconView menuBtn = makeIconBtn(UiKit.TablerIconView.MENU, "Меню навигации");
        menuBtn.setOnClickListener(v -> { menuBtn.playAnim(); openLeftDrawer(); });
        headerL1.addView(menuBtn);
        headerL1.addView(new View(act), new LinearLayout.LayoutParams(0, 1, 1f));

        UiKit.TablerIconView addFldBtn = makeIconBtn(UiKit.TablerIconView.FOLDER_PLUS, "Создать новую папку");
        addFldBtn.setOnClickListener(v -> {
            addFldBtn.playAnim();
            UiKit.showInputDialog(act, "Новая папка", "", "Имя папки...", "Создать", name -> {
                if (!name.isEmpty() && new File(curPath, name).mkdirs()) { UiKit.toast(act, "Папка создана"); navigateTo(curPath, false); }
            });
        });
        headerL1.addView(addFldBtn);

        eyeBtn.setOnClickListener(v -> {
            eyeBtn.playAnim(); FastFileEngine.toggleShowHiddenSession();
            boolean sh = FastFileEngine.isShowHiddenSession();
            eyeBtn.setState(sh ? ThemeManager.get().accent : 0xFFDDDDDD, false, false);
            UiKit.toast(act, sh ? "Скрытые папки показаны до выхода" : "Скрытые папки снова скрыты");
            navigateTo(curPath, false);
        });
        headerL1.addView(eyeBtn);

        viewBtn.setOnClickListener(v -> {
            listViewMode = !listViewMode; viewBtn.altMode = listViewMode; viewBtn.playAnim();
            act.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE).edit().putBoolean("explorer_list_mode", listViewMode).apply();
            colsBtn.setVisibility(listViewMode ? View.GONE : View.VISIBLE); renderEntries();
        });
        headerL1.addView(viewBtn);

        colsBtn.setVisibility(listViewMode ? View.GONE : View.VISIBLE);
        colsBtn.setOnClickListener(v -> showColsMenu(v));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, -2); clp.leftMargin = UiKit.dp(act, 3);
        headerL1.addView(colsBtn, clp);

        final UiKit.TablerIconView sortBtn = makeIconBtn(UiKit.TablerIconView.SORT, "Сортировка");
        sortBtn.setOnClickListener(v -> { sortBtn.playAnim(); showSortMenu(v); });
        headerL1.addView(sortBtn);

        final UiKit.TablerIconView searchBtn = makeIconBtn(UiKit.TablerIconView.SEARCH, "Поиск в папке");
        searchBtn.setOnClickListener(v -> {
            searchBtn.playAnim(); boolean vis = searchBar.getVisibility() == View.VISIBLE;
            if (vis) { searchInput.setText(""); searchQuery = ""; clearSearchFocus(); searchBar.setVisibility(View.GONE); }
            else { searchBar.setVisibility(View.VISIBLE); searchInput.setFocusable(true); searchInput.setFocusableInTouchMode(true); searchInput.requestFocus(); }
        });
        headerL1.addView(searchBtn);

        final UiKit.TablerIconView tagBtn = makeIconBtn(UiKit.TablerIconView.TAG, "Панель тегов");
        tagBtn.setOnClickListener(v -> { tagBtn.playAnim(); openRightDrawer(); });
        headerL1.addView(tagBtn);

        UiKit.TablerIconView b2Cancel = makeIconBtn(UiKit.TablerIconView.BACK, "Снять выделение");
        b2Cancel.setOnClickListener(v -> clearSelection());
        headerL2.addView(b2Cancel); headerL2.addView(selCount2, new LinearLayout.LayoutParams(0, -2, 1f));

        UiKit.TablerIconView b2Fav = makeIconBtn(UiKit.TablerIconView.HEART, "В избранное");
        b2Fav.setOnClickListener(v -> {
            b2Fav.playAnim(); String p = selectedPaths.iterator().next();
            Set<String> fav = repo.getStringSetPref("favorites_json");
            if (fav.contains(p)) { fav.remove(p); UiKit.toast(act, "Убрано из избранного"); }
            else { fav.add(p); UiKit.toast(act, "Добавлено в избранное"); }
            repo.saveStringSetPref("favorites_json", fav); clearSelection(); renderEntries();
        });
        headerL2.addView(b2Fav);

        UiKit.TablerIconView b2Ren = makeIconBtn(UiKit.TablerIconView.EDIT, "Переименовать");
        b2Ren.setOnClickListener(v -> { b2Ren.playAnim(); renameSingle(); }); headerL2.addView(b2Ren);

        UiKit.TablerIconView b2Hide = makeIconBtn(UiKit.TablerIconView.EYE_OFF, "Исключить (скрыть)");
        b2Hide.setOnClickListener(v -> { b2Hide.playAnim(); excludeSelected(); }); headerL2.addView(b2Hide);

        UiKit.TablerIconView b2Src = makeIconBtn(UiKit.TablerIconView.LINK, "Проверить источник");
        b2Src.setOnClickListener(v -> { b2Src.playAnim(); checkSourceSingle(); }); headerL2.addView(b2Src);

        UiKit.TablerIconView b2CopyPath = makeIconBtn(UiKit.TablerIconView.COPY, "Копировать адрес");
        b2CopyPath.setOnClickListener(v -> {
            b2CopyPath.playAnim(); String p = selectedPaths.iterator().next();
            ((android.content.ClipboardManager) act.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("path", p));
            UiKit.toast(act, "Путь скопирован"); clearSelection();
        });
        headerL2.addView(b2CopyPath);

        l2TagBtn.setOnClickListener(v -> {
            l2TagBtn.playAnim(); String p = selectedPaths.iterator().next(); clearSelection();
            ComicItem ci = new ComicItem(); ci.path = p; ci.folder = new File(p).getName(); ci.isGroup = true;
            XmlEditorScreen.openForItem(act, repo, ci, new ArrayList<TagItem>(), selectedTags, callbacks);
        });
        headerL2.addView(l2TagBtn);

        UiKit.TablerIconView b3Cancel = makeIconBtn(UiKit.TablerIconView.BACK, "Снять выделение");
        b3Cancel.setOnClickListener(v -> clearSelection());
        headerL3.addView(b3Cancel); headerL3.addView(selCount3, new LinearLayout.LayoutParams(0, -2, 1f));

        UiKit.TablerIconView b3All = makeIconBtn(UiKit.TablerIconView.CHECK_ALL, "Выбрать все");
        b3All.setOnClickListener(v -> { b3All.playAnim(); for (FastFileEngine.Entry e : allEntries) selectedPaths.add(e.path); updateSelectionHeader(); renderEntries(); });
        headerL3.addView(b3All);

        UiKit.TablerIconView b3Copy = makeIconBtn(UiKit.TablerIconView.COPY, "Копировать");
        b3Copy.setOnClickListener(v -> { b3Copy.playAnim(); batchCopyOrMove(false); }); headerL3.addView(b3Copy);

        UiKit.TablerIconView b3Move = makeIconBtn(UiKit.TablerIconView.MOVE, "Переместить");
        b3Move.setOnClickListener(v -> { b3Move.playAnim(); batchCopyOrMove(true); }); headerL3.addView(b3Move);

        UiKit.TablerIconView b3Ren = makeIconBtn(UiKit.TablerIconView.EDIT, "Пакетное переименование");
        b3Ren.setOnClickListener(v -> { b3Ren.playAnim(); batchRename(); }); headerL3.addView(b3Ren);

        UiKit.TablerIconView b3Hide = makeIconBtn(UiKit.TablerIconView.EYE_OFF, "Исключить (скрыть)");
        b3Hide.setOnClickListener(v -> { b3Hide.playAnim(); excludeSelected(); }); headerL3.addView(b3Hide);

        UiKit.TablerIconView b3Del = makeIconBtn(UiKit.TablerIconView.TRASH, "Удалить выбранное");
        b3Del.setState(0xFFFF6B6B, false, false);
        b3Del.setOnClickListener(v -> { b3Del.playAnim(); batchDelete(); }); headerL3.addView(b3Del);

        UiKit.TablerIconView b3Share = makeIconBtn(UiKit.TablerIconView.SHARE, "Отправить");
        b3Share.setOnClickListener(v -> { b3Share.playAnim(); batchShare(); }); headerL3.addView(b3Share);
    }

    private TextView makeDrawerSectionHeader(String title, boolean expanded) {
        TextView tv = new TextView(act); tv.setText(title + (expanded ? " ▴" : " ▾")); tv.setTextColor(ThemeManager.get().accent);
        tv.setTextSize(13.5f); tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(UiKit.dp(act, 4), UiKit.dp(act, 9), UiKit.dp(act, 4), UiKit.dp(act, 9)); return tv;
    }

    private TextView makeDrawerItem(String text, boolean active) {
        TextView tv = new TextView(act); tv.setText(text); tv.setTextColor(active ? ThemeManager.get().accent : Color.WHITE);
        tv.setTextSize(13f); tv.setSingleLine(true); tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setPadding(UiKit.dp(act, 10), UiKit.dp(act, 9), UiKit.dp(act, 4), UiKit.dp(act, 9)); return tv;
    }

    private void buildLeftDrawer() {
        leftDrawer.removeAllViews();
        TextView hSt = makeDrawerSectionHeader("Хранилища", storageExpanded);
        hSt.setOnClickListener(v -> { storageExpanded = !storageExpanded; buildLeftDrawer(); });
        leftDrawer.addView(hSt);
        if (storageExpanded) {
            TextView rRoot = makeDrawerItem("# Root", rootMode);
            rRoot.setOnClickListener(v -> { rootMode = true; act.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE).edit().putBoolean("explorer_root_mode", true).apply(); closeDrawers(); buildLeftDrawer(); navigateTo("/", true); });
            leftDrawer.addView(rRoot);
            for (final File st : FastFileEngine.detectStorageRoots(act)) {
                boolean isInt = st.getAbsolutePath().contains("emulated");
                TextView rSt = makeDrawerItem(isInt ? "Память" : ("SD (" + st.getName() + ")"), !rootMode && curPath.startsWith(st.getAbsolutePath()));
                rSt.setOnClickListener(v -> { rootMode = false; act.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE).edit().putBoolean("explorer_root_mode", false).apply(); closeDrawers(); buildLeftDrawer(); navigateTo(st.getAbsolutePath(), true); });
                leftDrawer.addView(rSt);
            }
        }
        leftDrawer.addView(UiKit.divider(act), new LinearLayout.LayoutParams(-1, 1));
        final List<String> favFolders = FastFileEngine.getFavFolders(act);
        TextView hFav = makeDrawerSectionHeader("Избранное", favExpanded);
        hFav.setOnClickListener(v -> { favExpanded = !favExpanded; buildLeftDrawer(); });
        leftDrawer.addView(hFav);
        if (favExpanded) {
            boolean curIsFav = favFolders.contains(curPath);
            TextView addCur = makeDrawerItem(curIsFav ? "✕ Убрать папку" : "+ Добавить папку", false);
            addCur.setTextColor(0xFFBBBBBB);
            addCur.setOnClickListener(v -> { FastFileEngine.toggleFavFolder(act, curPath); buildLeftDrawer(); });
            leftDrawer.addView(addCur);
            for (final String fp : favFolders) {
                TextView fit = makeDrawerItem(new File(fp).getName(), curPath.equals(fp));
                fit.setOnClickListener(v -> { closeDrawers(); navigateTo(fp, true); });
                leftDrawer.addView(fit);
            }
        }
        leftDrawer.addView(new View(act), new LinearLayout.LayoutParams(1, 0, 1f));
        leftDrawer.addView(UiKit.divider(act), new LinearLayout.LayoutParams(-1, 1));
        TextView setBtn = makeDrawerSectionHeader("Настройки", false);
        setBtn.setText("Настройки"); setBtn.setTextColor(Color.WHITE);
        setBtn.setOnClickListener(v -> { closeDrawers(); CatalogModals.showSettings(act, repo, new ArrayList<TagItem>(), callbacks); });
        leftDrawer.addView(setBtn);
    }

    private static void detachParent(View v) { if (v != null && v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v); }

    private void buildRightDrawer() {
        detachParent(tagSearchInput); detachParent(tagGroupBtn); detachParent(tagSortBtn); detachParent(tagsCloudWrap);
        rightDrawer.removeAllViews();
        TextView h = UiKit.titleText(act, "Теги папки"); h.setTextColor(ThemeManager.get().accent); h.setPadding(0, 0, 0, UiKit.dp(act, 8));
        rightDrawer.addView(h);

        boolean scanned = FastFileEngine.isBranchScanned(curPath);
        final Map<String, List<String>> subTags = FastFileEngine.getSubtreeTags(curPath);

        TextView bScan = UiKit.button(act, scanned ? "Пересканировать теги" : "Просканировать теги", 0);
        bScan.setOnClickListener(v -> {
            closeDrawers();
            final CatScanOverlay catOv = new CatScanOverlay(act);
            root.addView(catOv, new FrameLayout.LayoutParams(-1, -1));
            new Thread(() -> {
                FastFileEngine.scanBranchTags(curPath);
                act.runOnUiThread(() -> { catOv.stop(); root.removeView(catOv); buildRightDrawer(); openRightDrawer(); });
            }).start();
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, -2); blp.bottomMargin = UiKit.dp(act, 8);
        rightDrawer.addView(bScan, blp);

        TextView bCreate = UiKit.button(act, "Создать теги (+XML)", 1);
        bCreate.setOnClickListener(v -> { closeDrawers(); XmlEditorScreen.openMassForDir(act, root, repo, curPath, new ArrayList<TagItem>(), callbacks); });
        rightDrawer.addView(bCreate, blp);

        if (!scanned) return;
        if (subTags.isEmpty()) { TextView empty = UiKit.captionText(act, "В этой папке и подпапках XML-теги не найдены."); empty.setPadding(0, UiKit.dp(act, 8), 0, 0); rightDrawer.addView(empty); return; }

        tagSearchInput.setText(tagQuery);
        tagSearchInput.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) { tagQuery = s.toString().trim().toLowerCase(); renderRightCloud(subTags); }
            public void afterTextChanged(Editable e) {}
        });
        rightDrawer.addView(tagSearchInput, blp);

        LinearLayout rowControls = new LinearLayout(act);
        tagGroupBtn.setOnClickListener(v -> {
            tagGroup = "all".equals(tagGroup) ? "g" : ("g".equals(tagGroup) ? "p" : ("p".equals(tagGroup) ? "w" : "all"));
            tagGroupBtn.setText(("g".equals(tagGroup) ? "Жанр" : ("p".equals(tagGroup) ? "Художник" : ("w".equals(tagGroup) ? "Автор" : "Все"))) + " ▾");
            renderRightCloud(subTags);
        });
        tagSortBtn.setOnClickListener(v -> {
            tagSort = "pop".equals(tagSort) ? "alpha" : "pop";
            tagSortBtn.setText(("pop".equals(tagSort) ? "Популярные" : "А-Я") + " ▾");
            renderRightCloud(subTags);
        });
        rowControls.addView(tagGroupBtn, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams rclp = new LinearLayout.LayoutParams(0, -2, 1f); rclp.leftMargin = UiKit.dp(act, 6);
        rowControls.addView(tagSortBtn, rclp);
        rightDrawer.addView(rowControls, blp);
        rightDrawer.addView(tagsCloudWrap, new LinearLayout.LayoutParams(-1, -2));
        renderRightCloud(subTags);
    }

    private void renderRightCloud(final Map<String, List<String>> subTags) {
        tagsCloudWrap.removeAllViews();
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (List<String> list : subTags.values()) for (String raw : list) counts.put(raw, (counts.containsKey(raw) ? counts.get(raw) : 0) + 1);
        List<TagItem> items = new ArrayList<>();
        for (Map.Entry<String, Integer> en : counts.entrySet()) {
            TagItem ti = TagItem.parse(en.getKey());
            if (!"all".equals(tagGroup) && !tagGroup.equals(ti.type)) continue;
            if (!tagQuery.isEmpty() && !ti.name.toLowerCase().contains(tagQuery)) continue;
            items.add(new TagItem(en.getKey(), ti.type, ti.name, en.getValue()));
        }
        Collections.sort(items, (a, b) -> "pop".equals(tagSort) && b.count != a.count ? (b.count - a.count) : a.name.compareToIgnoreCase(b.name));
        CatalogModals.FlowLayout flow = new CatalogModals.FlowLayout(act);
        for (final TagItem ti : items) {
            boolean sel = selectedTags.contains(ti.raw);
            TextView chip = CatalogModals.tagChip(act, ti.name + " (" + ti.count + ")", ti.type, sel, false);
            chip.setOnClickListener(v -> { if (selectedTags.contains(ti.raw)) selectedTags.remove(ti.raw); else selectedTags.add(ti.raw); renderRightCloud(subTags); renderEntries(); });
            flow.addView(chip);
        }
        tagsCloudWrap.addView(flow);
    }

    private void openLeftDrawer() {
        scrim.setVisibility(View.VISIBLE); scrim.animate().cancel(); scrim.animate().alpha(1f).setDuration(200).start();
        leftScroll.setVisibility(View.VISIBLE); leftScroll.bringToFront();
        leftScroll.animate().cancel(); leftScroll.animate().translationX(0f).setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f)).setDuration(220).start();
    }

    private void openRightDrawer() {
        if (rightScroll.getVisibility() != View.VISIBLE) buildRightDrawer();
        scrim.setVisibility(View.VISIBLE); scrim.animate().cancel(); scrim.animate().alpha(1f).setDuration(200).start();
        rightScroll.setVisibility(View.VISIBLE); rightScroll.bringToFront();
        rightScroll.animate().cancel(); rightScroll.animate().translationX(0f).setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f)).setDuration(220).start();
    }

    private void closeDrawers() {
        int lw = leftScroll.getLayoutParams().width, rw = rightScroll.getLayoutParams().width;
        scrim.animate().cancel(); scrim.animate().alpha(0f).setDuration(180).withEndAction(() -> scrim.setVisibility(View.GONE)).start();
        leftScroll.animate().cancel(); leftScroll.animate().translationX(-lw).setInterpolator(new android.view.animation.DecelerateInterpolator(1.5f)).setDuration(200).withEndAction(() -> leftScroll.setVisibility(View.GONE)).start();
        rightScroll.animate().cancel(); rightScroll.animate().translationX(rw).setInterpolator(new android.view.animation.DecelerateInterpolator(1.5f)).setDuration(200).withEndAction(() -> rightScroll.setVisibility(View.GONE)).start();
    }

    public boolean handleBack() {
        if (leftScroll.getVisibility() == View.VISIBLE || rightScroll.getVisibility() == View.VISIBLE) { closeDrawers(); return true; }
        if (!selectedPaths.isEmpty()) { clearSelection(); return true; }
        if (searchBar.getVisibility() == View.VISIBLE) { searchInput.setText(""); searchQuery = ""; clearSearchFocus(); searchBar.setVisibility(View.GONE); return true; }
        File cur = new File(curPath), par = cur.getParentFile();
        if (par != null && !curPath.equals("/") && !curPath.equals("/storage/emulated/0")) { navigateTo(par.getAbsolutePath(), true); return true; }
        return false;
    }

    private void clearSearchFocus() {
        if (searchInput.hasFocus()) searchInput.clearFocus();
        searchInput.setFocusable(false); searchInput.setFocusableInTouchMode(false);
        ((android.view.inputmethod.InputMethodManager) act.getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(searchInput.getWindowToken(), 0);
    }

    private void navigateTo(String path, boolean savePref) {
        curPath = path; selectedPaths.clear(); updateSelectionHeader();
        if (savePref) act.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE).edit().putString("explorer_last_path", curPath).apply();
        renderCrumbs(); allEntries.clear(); allEntries.addAll(FastFileEngine.listDirFast(act, curPath, rootMode));
        renderEntries(); bodyScroll.scrollTo(0, 0);
    }

    private void renderCrumbs() {
        crumbsBox.removeAllViews();
        addCrumbChip("#", rootMode ? "/" : "/storage/emulated/0");
        String[] parts = curPath.split("/"); StringBuilder acc = new StringBuilder();
        for (String p : parts) { if (p.isEmpty()) continue; acc.append("/").append(p); crumbsBox.addView(UiKit.captionText(act, "  >  ")); addCrumbChip(p, acc.toString()); }
        crumbsScroll.post(() -> crumbsScroll.fullScroll(HorizontalScrollView.FOCUS_RIGHT));
    }

    private void addCrumbChip(String label, final String targetPath) {
        TextView tv = new TextView(act); tv.setText(label); tv.setTextColor(targetPath.equals(curPath) ? ThemeManager.get().accent : 0xFFCCCCCC);
        tv.setTextSize(12.5f); if (targetPath.equals(curPath)) tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(UiKit.dp(act, 4), UiKit.dp(act, 2), UiKit.dp(act, 4), UiKit.dp(act, 2));
        tv.setOnClickListener(v -> navigateTo(targetPath, true)); crumbsBox.addView(tv);
    }

    private boolean isLegacyFav(Set<String> favSet, String path) {
        if (favSet.contains(path) || favSet.contains(path + "/")) return true;
        if (path.endsWith("/") && favSet.contains(path.substring(0, path.length() - 1))) return true;
        return false;
    }

    private void renderEntries() {
        contentCol.removeAllViews();
        highlightFolders = act.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE).getBoolean("explorer_highlight_folders", false);
        List<FastFileEngine.Entry> dirs = new ArrayList<>(), pics = new ArrayList<>();
        Map<String, List<String>> subTags = FastFileEngine.getSubtreeTags(curPath);
        for (FastFileEngine.Entry e : allEntries) {
            if (!searchQuery.isEmpty() && !e.name.toLowerCase().contains(searchQuery)) continue;
            if (!selectedTags.isEmpty()) { List<String> et = subTags.get(e.path); if (et == null || !et.containsAll(selectedTags)) continue; }
            if (e.isDir) dirs.add(e); else pics.add(e);
        }
        Comparator<FastFileEngine.Entry> cmp = "date_desc".equals(sortMode) ? (a, b) -> Long.compare(b.mtime, a.mtime)
                : ("date_asc".equals(sortMode) ? (a, b) -> Long.compare(a.mtime, b.mtime)
                : ("name_desc".equals(sortMode) ? (a, b) -> b.name.compareToIgnoreCase(a.name)
                : (a, b) -> a.name.compareToIgnoreCase(b.name)));
        if ("rnd".equals(sortMode)) { Collections.shuffle(dirs); Collections.shuffle(pics); }
        else { Collections.sort(dirs, cmp); Collections.sort(pics, cmp); }
        if (dirs.isEmpty() && pics.isEmpty()) { contentCol.addView(UiKit.emptyState(act, "Папка пуста", "Нет изображений или подпапок")); return; }
        Set<String> favSet = repo.getStringSetPref("favorites_json");
        if (!dirs.isEmpty()) contentCol.addView(buildSection(dirs, true, favSet));
        if (!dirs.isEmpty() && !pics.isEmpty()) contentCol.addView(new View(act), new LinearLayout.LayoutParams(-1, UiKit.dp(act, 8)));
        if (!pics.isEmpty()) contentCol.addView(buildSection(pics, false, favSet));
    }

    private LinearLayout buildSection(List<FastFileEngine.Entry> items, boolean isDirSec, Set<String> favSet) {
        LinearLayout col = new LinearLayout(act); col.setOrientation(LinearLayout.VERTICAL);
        int cols = listViewMode ? 2 : gridCols, sw = act.getResources().getDisplayMetrics().widthPixels;
        int gap = UiKit.dp(act, listViewMode ? 4 : 1), cw = Math.max(1, (sw - gap * (cols + 1)) / cols);
        int ch = listViewMode ? UiKit.dp(act, 72) : ((isDirSec && !highlightFolders) ? cw : (int) (cw * 1.5f));
        for (int i = 0; i < items.size(); i += cols) {
            LinearLayout row = new LinearLayout(act); row.setOrientation(LinearLayout.HORIZONTAL); row.setPadding(gap, 0, gap, gap);
            for (int c = 0; c < cols; c++) {
                int idx = i + c; if (idx >= items.size()) break;
                FastFileEngine.Entry it = items.get(idx);
                View card = listViewMode ? makeListCard(it, cw, ch, favSet) : makeGridCard(it, cw, ch, favSet);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(cw, ch); if (c > 0) lp.leftMargin = gap; row.addView(card, lp);
            }
            col.addView(row);
        }
        return col;
    }

    private View makeGridCard(final FastFileEngine.Entry e, int cw, int ch, Set<String> favSet) {
        TileView tv = new TileView(act);
        ComicItem ci = new ComicItem(); ci.folder = e.name; ci.path = e.path; ci.isGroup = e.isDir && highlightFolders; ci.isCbz = e.isCbz; ci.cover = e.coverUri; ci.orig = e.coverUri;
        tv.bind(ci, isLegacyFav(favSet, e.path), false);
        if (selectedPaths.contains(e.path)) tv.setForeground(UiKit.boxBg(0x44FFD54F, ThemeManager.get().accent, UiKit.dp(act, 2), UiKit.dp(act, 4)));
        tv.setOnClickListener(v -> onEntryClick(e)); tv.setOnLongClickListener(v -> { toggleSelect(e); return true; }); return tv;
    }

    private View makeListCard(final FastFileEngine.Entry e, int cw, int ch, Set<String> favSet) {
        LinearLayout card = new LinearLayout(act); card.setGravity(Gravity.CENTER_VERTICAL);
        boolean sel = selectedPaths.contains(e.path), gold = e.isDir && highlightFolders;
        card.setBackground(UiKit.boxBg(sel ? 0x33FFD54F : 0xFF1A1A1E, sel ? ThemeManager.get().accent : (gold ? 0xFFFFD54F : 0x26FFFFFF), 1, UiKit.dp(act, 6)));
        int p = UiKit.dp(act, 4); card.setPadding(p, p, p, p);
        int imgSz = ch - p * 2;
        ImageView thumb = new ImageView(act); thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        CoverLoader.load(e.coverUri, e.coverUri, thumb, null);
        card.addView(thumb, new LinearLayout.LayoutParams(imgSz, imgSz));

        LinearLayout info = new LinearLayout(act); info.setOrientation(LinearLayout.VERTICAL); info.setGravity(Gravity.CENTER_VERTICAL);
        info.setPadding(UiKit.dp(act, 8), UiKit.dp(act, 2), UiKit.dp(act, 2), UiKit.dp(act, 2));
        TextView t1 = new TextView(act);
        t1.setText((isLegacyFav(favSet, e.path) ? "❤ " : "") + (e.isDir ? (e.name + " (" + e.childCount + ")") : e.name));
        t1.setTextColor(Color.WHITE); t1.setTextSize(14.5f); t1.setTypeface(null, Typeface.BOLD); t1.setMaxLines(2); t1.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(t1);
        String dt = e.mtime > 0 ? new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(new Date(e.mtime)) : "";
        TextView t2 = new TextView(act); t2.setText(dt); t2.setTextColor(0xFF999999); t2.setTextSize(12f); t2.setPadding(0, UiKit.dp(act, 3), 0, 0);
        info.addView(t2);
        card.addView(info, new LinearLayout.LayoutParams(0, imgSz, 1f));
        card.setOnClickListener(v -> onEntryClick(e)); card.setOnLongClickListener(v -> { toggleSelect(e); return true; }); return card;
    }

    private void onEntryClick(FastFileEngine.Entry e) {
        if (!selectedPaths.isEmpty()) { toggleSelect(e); return; }
        if (e.isDir && !e.isCbz) { navigateTo(e.path, true); return; }
        File target = e.isRootOnly ? FastFileEngine.stageRootFileToCache(act, e.path) : new File(e.path);
        if (target == null || !target.exists()) { UiKit.toast(act, "Не удалось открыть файл"); return; }
        String albPath = e.isCbz ? target.getAbsolutePath() : target.getParentFile().getAbsolutePath();
        String initPage = e.isCbz ? null : target.getName();
        AlbumScreen alb = new AlbumScreen(act, repo, deck, albPath, new File(albPath).getName(), initPage, repo.getStringSetPref("favorites_json"), null);
        if (act instanceof ru.hen.tai.MainActivity) ((ru.hen.tai.MainActivity) act).attachExternalAlbum(alb);
        alb.openStandaloneReader();
    }

    private void toggleSelect(FastFileEngine.Entry e) { UiKit.softVibrate(act); if (selectedPaths.contains(e.path)) selectedPaths.remove(e.path); else selectedPaths.add(e.path); updateSelectionHeader(); renderEntries(); }
    private void clearSelection() { selectedPaths.clear(); updateSelectionHeader(); renderEntries(); }
    private void updateSelectionHeader() {
        int n = selectedPaths.size();
        headerL1.setVisibility(n == 0 ? View.VISIBLE : View.GONE); headerL2.setVisibility(n == 1 ? View.VISIBLE : View.GONE); headerL3.setVisibility(n >= 2 ? View.VISIBLE : View.GONE);
        if (n == 1) { selCount2.setText("1"); l2TagBtn.setVisibility(new File(selectedPaths.iterator().next()).isDirectory() ? View.VISIBLE : View.GONE); }
        else if (n >= 2) selCount3.setText("Выбрано: " + n);
    }

    private void showColsMenu(View anchor) {
        PopupWindow pw = new PopupWindow(act); LinearLayout box = new LinearLayout(act); box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(UiKit.boxBg(0xFF1E1E1E, 0xFF444444, 1, UiKit.dp(act, 6)));
        for (int c = 3; c <= 6; c++) {
            final int val = c; TextView tv = UiKit.bodyText(act, val + " в ряд"); tv.setTextColor(gridCols == val ? ThemeManager.get().accent : Color.WHITE);
            tv.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 10), UiKit.dp(act, 14), UiKit.dp(act, 10));
            tv.setOnClickListener(v -> { pw.dismiss(); gridCols = val; colsBtn.setText(val + " ▾"); act.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE).edit().putInt("explorer_cols", val).apply(); renderEntries(); });
            box.addView(tv);
        }
        pw.setContentView(box); pw.setWidth(-2); pw.setHeight(-2); pw.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT)); pw.setOutsideTouchable(true); pw.setFocusable(true);
        pw.showAsDropDown(anchor, 0, UiKit.dp(act, 4));
    }

    private void showSortMenu(View anchor) {
        PopupWindow pw = new PopupWindow(act); LinearLayout box = new LinearLayout(act); box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(UiKit.boxBg(0xFF1E1E1E, 0xFF444444, 1, UiKit.dp(act, 6)));
        String[][] opts = {{"date", "По дате"}, {"name", "По имени"}, {"rnd", "Рандом"}};
        for (final String[] o : opts) {
            final String key = o[0]; boolean isAct = sortMode.equals(key) || sortMode.startsWith(key + "_"); String lbl = o[1];
            if (!"rnd".equals(key)) { boolean asc = sortMode.equals(key + "_asc"); lbl += isAct ? (asc ? " 🔺" : " 🔻") : ("name".equals(key) ? " 🔺" : " 🔻"); }
            TextView tv = UiKit.bodyText(act, lbl); tv.setTextColor(isAct ? ThemeManager.get().accent : Color.WHITE);
            tv.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 10), UiKit.dp(act, 14), UiKit.dp(act, 10));
            tv.setOnClickListener(v -> {
                pw.dismiss();
                if ("rnd".equals(key)) sortMode = "rnd";
                else if (sortMode.equals(key + "_desc")) sortMode = key + "_asc";
                else if (sortMode.equals(key + "_asc")) sortMode = key + "_desc";
                else sortMode = key + ("name".equals(key) ? "_asc" : "_desc");
                act.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE).edit().putString("explorer_sort", sortMode).apply(); renderEntries();
            });
            box.addView(tv);
        }
        pw.setContentView(box); pw.setWidth(-2); pw.setHeight(-2); pw.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT)); pw.setOutsideTouchable(true); pw.setFocusable(true);
        pw.showAsDropDown(anchor, 0, UiKit.dp(act, 4));
    }

    private void renameSingle() { final File f = new File(selectedPaths.iterator().next()); UiKit.showInputDialog(act, "Переименовать", f.getName(), "Новое имя...", "Сохранить", nn -> { if (!nn.isEmpty() && !nn.equals(f.getName()) && f.renameTo(new File(f.getParentFile(), nn))) { UiKit.toast(act, "Переименовано"); navigateTo(curPath, false); } }); }
    private void excludeSelected() { for (String p : selectedPaths) FastFileEngine.addHiddenPath(act, p); UiKit.toast(act, "Скрыто: " + selectedPaths.size()); navigateTo(curPath, false); }
    private void checkSourceSingle() { File f = new File(selectedPaths.iterator().next()); UiKit.showConfirmDialog(act, "Источник объекта", "Путь: " + f.getAbsolutePath() + "\nРазмер: " + (f.length() / 1024) + " КБ", "ОК", false, this::clearSelection); }
    private void batchCopyOrMove(final boolean move) { final List<String> targets = new ArrayList<>(selectedPaths); UiKit.showInputDialog(act, move ? "Переместить в папку" : "Копировать в папку", curPath, "Путь назначения...", move ? "Переместить" : "Копировать", dst -> { File dDir = new File(dst); if (!dDir.exists()) dDir.mkdirs(); int ok = 0; for (String p : targets) if (FastFileEngine.copyOrMove(new File(p), dDir, move)) ok++; UiKit.toast(act, (move ? "Перемещено: " : "Скопировано: ") + ok); navigateTo(curPath, false); }); }
    private void batchRename() { final List<String> targets = new ArrayList<>(selectedPaths); UiKit.showInputDialog(act, "Пакетное переименование", "File_", "Префикс...", "Применить", pref -> { if (pref.isEmpty()) return; int idx = 1; for (String p : targets) { File f = new File(p); String n = f.getName(); int dot = n.lastIndexOf('.'); String ext = (!f.isDirectory() && dot != -1) ? n.substring(dot) : ""; f.renameTo(new File(f.getParentFile(), String.format(Locale.US, "%s%03d%s", pref, idx++, ext))); } UiKit.toast(act, "Переименовано: " + targets.size()); navigateTo(curPath, false); }); }
    private void batchDelete() { final List<String> targets = new ArrayList<>(selectedPaths); UiKit.showConfirmDialog(act, "Удалить выбранное (" + targets.size() + ")", "Файлы будут удалены безвозвратно.", "Удалить", true, () -> { for (String p : targets) { ComicRepo.cleanDir(new File(p)); new File(p).delete(); } UiKit.toast(act, "Удалено: " + targets.size()); navigateTo(curPath, false); }); }
    private void batchShare() { ArrayList<Uri> uris = new ArrayList<>(); for (String p : selectedPaths) { File f = new File(p); if (f.isFile()) uris.add(Uri.fromFile(f)); } if (uris.isEmpty()) { UiKit.toast(act, "Выберите файлы для отправки"); return; } Intent it = new Intent(Intent.ACTION_SEND_MULTIPLE); it.setType("image/*"); it.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris); act.startActivity(Intent.createChooser(it, "Отправить")); clearSelection(); }
}
