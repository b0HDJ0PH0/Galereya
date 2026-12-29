package com.comic.catalognj;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;

public class TileView extends FrameLayout {
    private final ImageView img;
    private final TextView fallback;
    private final LinearLayout badges;
    private final UiKit.TablerIconView heartBadge, todoBadge;
    private GradientDrawable bgNorm, bgGold;

    public TileView(Context c) {
        super(c);
        setClipToOutline(true);
        img = new ImageView(c);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        addView(img, new LayoutParams(-1, -1));

        fallback = new TextView(c);
        fallback.setTextColor(0xFF999999);
        fallback.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        fallback.setGravity(Gravity.CENTER);
        fallback.setPadding(UiKit.dp(c, 4), UiKit.dp(c, 4), UiKit.dp(c, 4), UiKit.dp(c, 4));
        fallback.setMaxLines(4);
        fallback.setEllipsize(TextUtils.TruncateAt.END);
        addView(fallback, new LayoutParams(-1, -1));

        badges = new LinearLayout(c);
        badges.setOrientation(LinearLayout.HORIZONTAL);
        int bsz = UiKit.dp(c, 17);
        heartBadge = new UiKit.TablerIconView(c, UiKit.TablerIconView.HEART);
        heartBadge.setState(0xFFFF1744, true, true);
        badges.addView(heartBadge, new LinearLayout.LayoutParams(bsz, bsz));

        todoBadge = new UiKit.TablerIconView(c, UiKit.TablerIconView.HOURGLASS);
        todoBadge.setState(0xFFFF1744, false, true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(bsz, bsz);
        tlp.leftMargin = UiKit.dp(c, 3);
        badges.addView(todoBadge, tlp);

        setOnTouchListener((v, ev) -> {
            int a = ev.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) { animate().scaleX(0.92f).scaleY(0.92f).setDuration(100).start(); postDelayed(this::resetPress, 160); }
            else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) resetPress();
            return false;
        });
        LayoutParams blp = new LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        blp.setMargins(UiKit.dp(c, 4), UiKit.dp(c, 4), 0, 0);
        addView(badges, blp);
    }

    public void resetPress() { animate().cancel(); setScaleX(1f); setScaleY(1f); }
    public void updateBadges(boolean isFav, boolean isTodo) {
        heartBadge.setVisibility(isFav ? VISIBLE : GONE);
        todoBadge.setVisibility(isTodo ? VISIBLE : GONE);
        badges.setVisibility((isFav || isTodo) ? VISIBLE : GONE);
    }

    public void bind(ComicItem it, boolean isFav, boolean isTodo) {
        resetPress();
        if (bgNorm == null) {
            bgNorm = UiKit.tileGradBg(getContext(), false);
            bgGold = UiKit.tileGradBg(getContext(), true);
        }
        setBackground(it.isGroup ? bgGold : bgNorm);
        int pad = it.isGroup ? UiKit.dp(getContext(), 1.5f) : 0;
        setPadding(pad, pad, pad, pad);
        updateBadges(isFav, isTodo);

        fallback.setText(it.folder);
        if ((it.cover != null && !it.cover.isEmpty()) || (it.orig != null && !it.orig.isEmpty())) {
            fallback.setVisibility(GONE);
            img.setVisibility(VISIBLE);
            CoverLoader.load(it.cover, it.orig, img, () -> {
                img.setVisibility(GONE);
                fallback.setVisibility(VISIBLE);
            });
        } else {
            img.setVisibility(GONE);
            fallback.setVisibility(VISIBLE);
        }
    }
}
