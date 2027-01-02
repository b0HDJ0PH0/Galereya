# 1. UiKit.java: круглый бегунок 44dp с 50% прозрачностью, ориентированный на общую высоту скролла
uk = open("src/ru/hen/tai/ui/UiKit.java", encoding="utf-8").read()

idx = uk.find("public static void attachFastScrollHandle(")
assert idx != -1, "FAIL find attachFastScrollHandle"

new_handle = '''public static void attachFastScrollHandle(final android.widget.AbsListView listView,
                                              final android.widget.FrameLayout container,
                                              final int topMargin, final int bottomMargin,
                                              final OnFastScroll onJump) {
        listView.setVerticalScrollBarEnabled(false);
        listView.setScrollBarSize(0);
        listView.setFastScrollEnabled(false);

        final Context ctx = container.getContext();
        final int sz = dp(ctx, 44);
        final View handle = new View(ctx);
        int fill50 = (ThemeManager.get().accent & 0x00FFFFFF) | 0x80000000;
        handle.setBackground(boxBg(fill50, 0x99FFFFFF, dp(ctx, 1.5f), sz / 2f));
        handle.setAlpha(0f);
        handle.setVisibility(View.GONE);

        android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(sz, sz, android.view.Gravity.TOP | android.view.Gravity.END);
        lp.rightMargin = dp(ctx, 6);
        container.addView(handle, lp);

        final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());
        final boolean[] dragging = {false};
        final boolean[] visible = {false};
        final float[] smoothRatio = {-1f};

        final Runnable hideRun = () -> {
            if (!dragging[0] && visible[0]) {
                visible[0] = false;
                handle.animate().cancel();
                handle.animate().alpha(0f).setDuration(300).withLayer().withEndAction(() -> {
                    if (!visible[0] && !dragging[0]) handle.setVisibility(View.GONE);
                }).start();
            }
        };

        final Runnable showRun = () -> {
            ui.removeCallbacks(hideRun);
            if (!visible[0]) {
                visible[0] = true;
                handle.setVisibility(View.VISIBLE);
                handle.bringToFront();
                handle.animate().cancel();
                handle.animate().alpha(1f).setDuration(150).withLayer().start();
            }
        };

        handle.setOnTouchListener((v, ev) -> {
            int tot = listView.getCount();
            if (tot <= 1 || listView.getVisibility() != View.VISIBLE) return false;
            int ac = ev.getActionMasked();
            float topLim = topMargin;
            float botLim = Math.max(topLim + 1f, container.getHeight() - bottomMargin - sz);
            if (ac == android.view.MotionEvent.ACTION_DOWN) {
                dragging[0] = true;
                showRun.run();
                handle.animate().scaleX(1.15f).scaleY(1.15f).setDuration(90).start();
                return true;
            } else if (ac == android.view.MotionEvent.ACTION_MOVE) {
                int[] loc = new int[2];
                container.getLocationOnScreen(loc);
                float ny = Math.max(topLim, Math.min(botLim, ev.getRawY() - loc[1] - sz * 0.5f));
                handle.setTranslationY(ny);
                float ratio = (ny - topLim) / Math.max(1f, botLim - topLim);
                smoothRatio[0] = ratio;
                int target = Math.max(0, Math.min(tot - 1, Math.round(ratio * (tot - 1))));
                if (onJump != null) onJump.onJump(target, tot);
                return true;
            } else if (ac == android.view.MotionEvent.ACTION_UP || ac == android.view.MotionEvent.ACTION_CANCEL) {
                dragging[0] = false;
                handle.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
                ui.removeCallbacks(hideRun);
                ui.postDelayed(hideRun, 1100);
                return true;
            }
            return false;
        });

        java.lang.reflect.Method mOff = null, mRng = null, mExt = null;
        try {
            mOff = android.view.View.class.getDeclaredMethod("computeVerticalScrollOffset"); mOff.setAccessible(true);
            mRng = android.view.View.class.getDeclaredMethod("computeVerticalScrollRange"); mRng.setAccessible(true);
            mExt = android.view.View.class.getDeclaredMethod("computeVerticalScrollExtent"); mExt.setAccessible(true);
        } catch (Exception ignored) {}
        final java.lang.reflect.Method fOff = mOff, fRng = mRng, fExt = mExt;

        listView.setOnScrollListener(new android.widget.AbsListView.OnScrollListener() {
            @Override public void onScrollStateChanged(android.widget.AbsListView v, int s) {
                if (v.getVisibility() != View.VISIBLE || v.getCount() <= 1) return;
                if (s != SCROLL_STATE_IDLE) showRun.run();
                else { ui.removeCallbacks(hideRun); ui.postDelayed(hideRun, 1100); }
            }
            @Override public void onScroll(android.widget.AbsListView v, int first, int vis, int tot) {
                if (v.getVisibility() != View.VISIBLE || tot <= 1 || container.getHeight() <= 0) return;
                if (!dragging[0]) {
                    float topLim = topMargin;
                    float botLim = Math.max(topLim + 1f, container.getHeight() - bottomMargin - sz);
                    float rawRatio = -1f;
                    if (fOff != null && fRng != null && fExt != null) {
                        try {
                            int off = (Integer) fOff.invoke(v);
                            int rng = (Integer) fRng.invoke(v);
                            int ext = (Integer) fExt.invoke(v);
                            int denom = Math.max(1, rng - ext);
                            rawRatio = Math.min(1f, Math.max(0f, (float) off / denom));
                        } catch (Exception ignored) {}
                    }
                    if (rawRatio < 0f) {
                        int maxFirst = Math.max(1, tot - Math.max(1, vis));
                        rawRatio = Math.min(1f, Math.max(0f, (float) first / maxFirst));
                    }
                    if (smoothRatio[0] < 0f) smoothRatio[0] = rawRatio;
                    else smoothRatio[0] += (rawRatio - smoothRatio[0]) * 0.35f;
                    handle.setTranslationY(topLim + smoothRatio[0] * (botLim - topLim));
                }
            }
        });
    }
}
'''

uk = uk[:idx] + new_handle
open("src/ru/hen/tai/ui/UiKit.java", "w", encoding="utf-8").write(uk)

# 2. AlbumScreen.java: поведение верхней панели СТРОГО в режиме зума (и в постраничном, и в вебтуне)
alb = open("src/ru/hen/tai/screens/AlbumScreen.java", encoding="utf-8").read()

# В постраничном onSingleTapConfirmed: если zoomBox.isZoomed() -> ничего не делаем с шапкой!
old_stap = "public boolean onSingleTapConfirmed(MotionEvent e){if(!rtlMode)return false;"
new_stap = "public boolean onSingleTapConfirmed(MotionEvent e){if(!rtlMode || (zoomBox != null && zoomBox.isZoomed()))return false;"
assert old_stap in alb, "FAIL onSingleTapConfirmed"
alb = alb.replace(old_stap, new_stap, 1)

# В ZoomLayout: при входе в зум (пинч или дабл-тап в вебтуне/постраничном) сразу прячем шапку через onZoomEnter
old_zl = "public Runnable onCenterTap;"
new_zl = "public Runnable onCenterTap;\n        public Runnable onZoomEnter;"
assert old_zl in alb, "FAIL ZoomLayout field"
alb = alb.replace(old_zl, new_zl, 1)

old_sb = "public boolean onScaleBegin(ScaleGestureDetector d){isScaling = true;return true;}"
new_sb = "public boolean onScaleBegin(ScaleGestureDetector d){isScaling = true; if (onZoomEnter != null) onZoomEnter.run(); return true;}"
assert old_sb in alb, "FAIL onScaleBegin"
alb = alb.replace(old_sb, new_sb, 1)

old_dt = "else{scale = 2.2f;posX = x *(1f - scale);posY = y *(1f - scale);clamp();invalidate();}"
new_dt = "else{scale = 2.2f;posX = x *(1f - scale);posY = y *(1f - scale);clamp();if (onZoomEnter != null) onZoomEnter.run();invalidate();}"
assert old_dt in alb, "FAIL toggleDoubleTap"
alb = alb.replace(old_dt, new_dt, 1)

# Подключаем zoomBox.onZoomEnter в openReaderScreen после создания readerHeader
old_hh_add = "readerRoot.addView(readerHeader,new FrameLayout.LayoutParams(-1,hh));"
new_hh_add = "readerRoot.addView(readerHeader,new FrameLayout.LayoutParams(-1,hh));\n        zoomBox.onZoomEnter = () -> { if (readerHeader != null && readerHeader.getTranslationY() >= -1f) readerHeader.animate().translationY(-readerHeader.getHeight()).setDuration(140).start(); };"
assert old_hh_add in alb, "FAIL readerHeader add"
alb = alb.replace(old_hh_add, new_hh_add, 1)

open("src/ru/hen/tai/screens/AlbumScreen.java", "w", encoding="utf-8").write(alb)
print("ZOOM_AND_HANDLE_OK")
