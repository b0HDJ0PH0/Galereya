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

public class TileView extends FrameLayout {
    public static class FolderSvgView extends View {
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path path = new android.graphics.Path();
        public FolderSvgView(Context c) {
            super(c);
            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setColor(0xFF8E8E93);
            p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            p.setStrokeJoin(android.graphics.Paint.Join.ROUND);
        }
        @Override protected void onDraw(android.graphics.Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float sz = Math.min(w, h) * 0.60f;
            float s = sz / 24f;
            c.save();
            c.translate((w - sz) * 0.5f, (h - sz) * 0.36f);
            p.setStrokeWidth(2f * s);
            path.reset();
            path.moveTo(3 * s, 8.2f * s);
            path.cubicTo(3 * s, 7.08f * s, 3 * s, 6.52f * s, 3.22f * s, 6.09f * s);
            path.cubicTo(3.41f * s, 5.72f * s, 3.72f * s, 5.41f * s, 4.09f * s, 5.22f * s);
            path.cubicTo(4.52f * s, 5 * s, 5.08f * s, 5 * s, 6.2f * s, 5 * s);
            path.lineTo(9.67f * s, 5 * s);
            path.cubicTo(10.16f * s, 5 * s, 10.41f * s, 5 * s, 10.64f * s, 5.06f * s);
            path.cubicTo(10.84f * s, 5.10f * s, 11.04f * s, 5.19f * s, 11.22f * s, 5.29f * s);
            path.cubicTo(11.42f * s, 5.42f * s, 11.59f * s, 5.59f * s, 11.94f * s, 5.94f * s);
            path.lineTo(12.06f * s, 6.06f * s);
            path.cubicTo(12.41f * s, 6.41f * s, 12.58f * s, 6.58f * s, 12.78f * s, 6.71f * s);
            path.cubicTo(12.96f * s, 6.81f * s, 13.16f * s, 6.90f * s, 13.36f * s, 6.94f * s);
            path.cubicTo(13.59f * s, 7 * s, 13.84f * s, 7 * s, 14.33f * s, 7 * s);
            path.lineTo(17.8f * s, 7 * s);
            path.cubicTo(18.92f * s, 7 * s, 19.48f * s, 7 * s, 19.91f * s, 7.22f * s);
            path.cubicTo(20.28f * s, 7.41f * s, 20.59f * s, 7.72f * s, 20.78f * s, 8.09f * s);
            path.cubicTo(21 * s, 8.52f * s, 21 * s, 9.08f * s, 21 * s, 10.2f * s);
            path.lineTo(21 * s, 15.8f * s);
            path.cubicTo(21 * s, 16.92f * s, 21 * s, 17.48f * s, 20.78f * s, 17.91f * s);
            path.cubicTo(20.59f * s, 18.28f * s, 20.28f * s, 18.59f * s, 19.91f * s, 18.78f * s);
            path.cubicTo(19.48f * s, 19 * s, 18.92f * s, 19 * s, 17.8f * s, 19 * s);
            path.lineTo(6.2f * s, 19 * s);
            path.cubicTo(5.08f * s, 19 * s, 4.52f * s, 19 * s, 4.09f * s, 18.78f * s);
            path.cubicTo(3.72f * s, 18.59f * s, 3.41f * s, 18.28f * s, 3.22f * s, 17.91f * s);
            path.cubicTo(3 * s, 17.48f * s, 3 * s, 16.92f * s, 3 * s, 15.8f * s);
            path.close();
            c.drawPath(path, p);
            c.restore();
        }
    }
 public static boolean showBadges = true;
    private final ImageView img; private final FolderSvgView folderSvg; private View glass;
    private final TextView fallback, cbzBadge;
    private final LinearLayout badges;
    private final UiKit.TablerIconView heartBadge, todoBadge;
    private GradientDrawable bgNorm, bgGold;

    public TileView(Context c) {
        super(c);
        setClipToOutline(true);
        img = new ImageView(c);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        addView(img, new LayoutParams(-1, -1)); folderSvg = new FolderSvgView(c); folderSvg.setVisibility(GONE); addView(folderSvg, new LayoutParams(-1, -1));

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
            boolean isDir = (it.cover != null && it.cover.startsWith("dir://"));
            folderSvg.setVisibility(GONE);
            fallback.setGravity(Gravity.CENTER);
            CoverLoader.load(it.cover, it.orig, img, () -> {
                img.setVisibility(GONE);
                if (isDir) {
                    folderSvg.setVisibility(VISIBLE);
                    fallback.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
                    fallback.setPadding(UiKit.dp(getContext(), 4), 0, UiKit.dp(getContext(), 4), UiKit.dp(getContext(), 6));
                }
                fallback.setVisibility(VISIBLE);
            });
        } else {
            img.setVisibility(GONE);
            fallback.setVisibility(VISIBLE);
        }
    }
}
