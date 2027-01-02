ma = open("src/ru/hen/tai/MainActivity.java", encoding="utf-8").read()

ma = ma.replace(
    "private CatPeekManager catPeek;",
    "private CatPeekManager catPeek;\n    private FrameLayout mainRoot;", 1
)

assert "FrameLayout root = new FrameLayout(this);" in ma, "FAIL root decl"
ma = ma.replace(
    "FrameLayout root = new FrameLayout(this);",
    "FrameLayout root = new FrameLayout(this);\n        mainRoot = root;\n        root.setFocusable(true);\n        root.setFocusableInTouchMode(true);", 1
)

old_mg_scroll = "public void onScrollStateChanged(AbsListView v, int s) {"
if old_mg_scroll not in ma:
    old_mg_scroll = "public void onScrollStateChanged(AbsListView v,int s){"
assert old_mg_scroll in ma, "FAIL mainGrid scroll"
ma = ma.replace(
    old_mg_scroll,
    old_mg_scroll + "\n                if (s != SCROLL_STATE_IDLE) clearSearchFocus();", 1
)

helper_fn = '''    private void clearSearchFocus() {
        if (albumInput != null && albumInput.hasFocus()) albumInput.clearFocus();
        if (tagInput != null && tagInput.hasFocus()) tagInput.clearFocus();
        if (mainRoot != null) {
            mainRoot.requestFocus();
            android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(mainRoot.getWindowToken(), 0);
        }
    }
'''
assert "private void updateFilterBtns()" in ma
ma = ma.replace("private void updateFilterBtns()", helper_fn + "\n    private void updateFilterBtns()", 1)

assert "pathScroll.addView(pathBox);" in ma
ma = ma.replace(
    "pathScroll.addView(pathBox);",
    "pathScroll.addView(pathBox);\n        pathScroll.setOnTouchListener((v, ev) -> { if (ev.getActionMasked() == MotionEvent.ACTION_MOVE) clearSearchFocus(); return false; });", 1
)
open("src/ru/hen/tai/MainActivity.java", "w", encoding="utf-8").write(ma)

cr = open("src/ru/hen/tai/data/ComicRepo.java", encoding="utf-8").read()
old_root_skip = "if (!dir.equals(root) && imgs.size() >= 2) {"
if old_root_skip not in cr:
    old_root_skip = "if(!dir.equals(root)&& imgs.size()>= 2){"
assert old_root_skip in cr, "FAIL root check in ComicRepo"
cr = cr.replace(old_root_skip, "if (imgs.size() >= 2) {", 1)
open("src/ru/hen/tai/data/ComicRepo.java", "w", encoding="utf-8").write(cr)

print("SEARCH_AND_CAMERA_OK")
