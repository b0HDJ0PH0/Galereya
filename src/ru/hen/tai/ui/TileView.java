package ru.hen.tai.ui;

import ru.hen.tai.data.*;
import ru.hen.tai.ui.*;
import ru.hen.tai.screens.*;


import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;

public class TileView extends FrameLayout { public static boolean showBadges = true;
    private final ImageView img;private View glass;
    private final TextView fallback, cbzBadge;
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
        fallback.setTextColor(0xFFE0E0E0);
        fallback.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f); fallback.setTypeface(null, android.graphics.Typeface.BOLD);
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
            if (a == MotionEvent.ACTION_DOWN) {
                animate().cancel();
                animate().scaleX(0.965f).scaleY(0.965f).setDuration(85).start();
                if (glass != null) { glass.animate().cancel(); glass.animate().alpha(1f).setDuration(85).start(); }
                postDelayed(this::releaseAnim, 150);
            } else if (a == MotionEvent.ACTION_MOVE) {
                if (ev.getX() < 0 || ev.getY() < 0 || ev.getX() > getWidth() || ev.getY() > getHeight()) releaseAnim();
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                releaseAnim();
            }
            return false;
        });
        cbzBadge = new TextView(c);
        cbzBadge.setText("CBZ");
        cbzBadge.setBackgroundColor(0xB8000000);
        cbzBadge.setTextColor(0xFFCCCCCC);
        cbzBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        cbzBadge.setPadding(UiKit.dp(c, 4), UiKit.dp(c, 1), UiKit.dp(c, 4), UiKit.dp(c, 1));
        cbzBadge.setVisibility(GONE);
        LayoutParams clp = new LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
        clp.setMargins(0, 0, UiKit.dp(c, 2), UiKit.dp(c, 2));
        addView(cbzBadge, clp);

        LayoutParams blp = new LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        blp.setMargins(UiKit.dp(c, 4), UiKit.dp(c, 4), 0, 0);
        addView(badges, blp); glass = new View(c); GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0x68FFFFFF, 0x24FFFFFF, 0x08FFFFFF}); gd.setStroke(UiKit.dp(getContext(), 1), 0x55FFFFFF); glass.setBackground(gd); glass.setAlpha(0f); addView(glass, new LayoutParams(-1, -1));
    }

    private void releaseAnim() { animate().cancel(); animate().scaleX(1f).scaleY(1f).setDuration(110).start(); if (glass != null) { glass.animate().cancel(); glass.animate().alpha(0f).setDuration(110).start(); } }
    public void resetPress() { animate().cancel(); setScaleX(1f); setScaleY(1f); if (glass != null) { glass.animate().cancel(); glass.setAlpha(0f); } }
    public void updateBadges(boolean isFav, boolean isTodo) {
        heartBadge.setVisibility(isFav ? VISIBLE : GONE);
        todoBadge.setVisibility(isTodo ? VISIBLE : GONE);
        badges.setVisibility((isFav || isTodo) ? VISIBLE : GONE);
    }

    public static String detectFormatBadge(ComicItem it) {
        if (!showBadges || it == null) return "";
        if (it.isCbz && !it.sepBefore) return "CBZ";
        if (!it.sepBefore && !it.isGroup && (it.orig == null || it.orig.isEmpty())) return "";
        String src = (it.orig != null && !it.orig.isEmpty()) ? it.orig : (it.sepBefore ? it.folder : "");
        int q = src.indexOf('?'); if (q != -1) src = src.substring(0, q);
        int dot = src.lastIndexOf('.');
        if (dot != -1 && dot < src.length() - 1) {
            String ext = src.substring(dot + 1).toUpperCase();
            if ("JPEG".equals(ext)) ext = "JPG";
            if (ext.length() <= 5) return ext;
        }
        return "";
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
        String fmt = detectFormatBadge(it); if (!fmt.isEmpty()) { UiKit.styleFormatBadge(cbzBadge, fmt); cbzBadge.setVisibility(VISIBLE); } else { cbzBadge.setVisibility(GONE); }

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
