package com.comic.catalognj;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.View;

public class UiKit {
    public static void showMenuAtTouch(android.widget.PopupWindow pw, View menu, View root, float rawX, float rawY) {
        menu.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int mw = menu.getMeasuredWidth(), mh = menu.getMeasuredHeight();
        int sw = root.getResources().getDisplayMetrics().widthPixels, sh = root.getResources().getDisplayMetrics().heightPixels;
        int x = Math.max(dp(root.getContext(), 8), Math.min((int)(rawX - mw * 0.35f), sw - mw - dp(root.getContext(), 8)));
        int y = Math.max(dp(root.getContext(), 8), Math.min((int)(rawY + dp(root.getContext(), 6)), sh - mh - dp(root.getContext(), 8)));
        menu.setPivotX(Math.max(0, Math.min(mw, rawX - x)));
        menu.setPivotY(0f);
        menu.setScaleX(0.86f); menu.setScaleY(0.86f); menu.setAlpha(0f);
        pw.showAtLocation(root, android.view.Gravity.NO_GRAVITY, x, y);
        menu.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(140).start();
    }
    public static class NeonDividerView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float phase = 0f;
        public NeonDividerView(Context c) { super(c); p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), cy = h / 2f, pad = dp(getContext(), 10);
            if (w <= pad * 2) return;
            phase = (phase + 0.012f) % 1f;
            float mid = 0.25f + 0.5f * (float)(0.5 + 0.5 * Math.sin(phase * Math.PI * 2));
            p.setStrokeWidth(dp(getContext(), 2f));
            p.setShader(new LinearGradient(pad, cy, w - pad, cy,
                new int[]{0x00FFD54F, 0xFFFFD54F, ThemeManager.get().accent, 0x00BB86FC},
                new float[]{0f, Math.max(0.15f, mid - 0.12f), Math.min(0.85f, mid + 0.12f), 1f},
                Shader.TileMode.CLAMP));
            c.drawLine(pad, cy, w - pad, cy, p);
            postInvalidateDelayed(35);
        }
    }
    public static void softVibrate(Context c) {
        android.os.Vibrator vb = (android.os.Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
        if (vb == null) return;
        if (false) {}
        else vb.vibrate(15);
    }
    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static GradientDrawable boxBg(int fill, int strokeColor, int strokePx, float radiusPx) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        if (strokePx > 0) gd.setStroke(strokePx, strokeColor);
        gd.setCornerRadius(radiusPx);
        return gd;
    }

    public static GradientDrawable tileGradBg(Context c, boolean gold) {
        ThemeManager.Scheme sc = ThemeManager.get();
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{sc.cardTop, sc.cardBot});
        gd.setCornerRadius(dp(c, 4));
        gd.setStroke(dp(c, 1), gold ? 0xFFFFD54F : 0x26FFFFFF);
        return gd;
    }

    public static class TablerIconView extends View {
        public static final int HEART = 1, HOURGLASS = 2, REFRESH = 3, SETTINGS = 4, BACK = 5, SUN = 6, CROP = 7;
        private final int type;
        private int color = 0xFFDDDDDD;
        private boolean filled = false;
        private boolean outlineBlack = false;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        public TablerIconView(Context c, int type) {
            super(c);
            this.type = type;
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
        }

        public void setState(int color, boolean filled, boolean outlineBlack) {
            this.color = color;
            this.filled = filled;
            this.outlineBlack = outlineBlack;
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float s = Math.min(w, h) / 24f;
            c.save();
            c.translate((w - 24f * s) / 2f, (h - 24f * s) / 2f);
            path.reset();
            if (type == HEART) {
                path.moveTo(19.5f * s, 12.572f * s);
                path.lineTo(12f * s, 20f * s);
                path.lineTo(4.5f * s, 12.572f * s);
                path.cubicTo(1.8f * s, 9.8f * s, 3.8f * s, 5f * s, 7.7f * s, 5f * s);
                path.cubicTo(9.8f * s, 5f * s, 11.2f * s, 6.2f * s, 12f * s, 7.4f * s);
                path.cubicTo(12.8f * s, 6.2f * s, 14.2f * s, 5f * s, 16.3f * s, 5f * s);
                path.cubicTo(20.2f * s, 5f * s, 22.2f * s, 9.8f * s, 19.5f * s, 12.572f * s);
                path.close();
                if (outlineBlack) {
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3.4f * s); p.setColor(Color.BLACK);
                    c.drawPath(path, p);
                }
                p.setStyle(filled ? Paint.Style.FILL : Paint.Style.STROKE);
                p.setStrokeWidth(2f * s); p.setColor(color);
                c.drawPath(path, p);
            } else if (type == HOURGLASS) {
                buildHourglass(s);
                if (outlineBlack) {
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3.8f * s); p.setColor(Color.BLACK);
                    c.drawPath(path, p);
                }
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.1f * s); p.setColor(color);
                c.drawPath(path, p);
            } else if (type == REFRESH) {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
                RectF r = new RectF(4 * s, 4 * s, 20 * s, 20 * s);
                c.drawArc(r, 200, 140, false, p);
                c.drawLine(4 * s, 5 * s, 4 * s, 9 * s, p); c.drawLine(4 * s, 9 * s, 8 * s, 9 * s, p);
                c.drawArc(r, 20, 140, false, p);
                c.drawLine(20 * s, 19 * s, 20 * s, 15 * s, p); c.drawLine(20 * s, 15 * s, 16 * s, 15 * s, p);
            } else if (type == SETTINGS) {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
                c.drawCircle(12 * s, 12 * s, 3.2f * s, p);
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4.0;
                    float x1 = (float)(12 + Math.cos(a) * 6.5) * s, y1 = (float)(12 + Math.sin(a) * 6.5) * s;
                    float x2 = (float)(12 + Math.cos(a) * 9.2) * s, y2 = (float)(12 + Math.sin(a) * 9.2) * s;
                    c.drawLine(x1, y1, x2, y2, p);
                }
                c.drawCircle(12 * s, 12 * s, 6.8f * s, p);
            } else if (type == BACK) {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
                c.drawLine(5 * s, 12 * s, 19 * s, 12 * s, p);
                c.drawLine(5 * s, 12 * s, 11 * s, 18 * s, p);
                c.drawLine(5 * s, 12 * s, 11 * s, 6 * s, p);
            } else if (type == SUN) {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
                c.drawCircle(12 * s, 12 * s, 4 * s, p);
                float[][] rays = {{12,3,12,3.01f},{12,21,12,21.01f},{3,12,3.01f,12},{21,12,21.01f,12},{5.6f,5.6f,5.61f,5.61f},{18.4f,18.4f,18.41f,18.41f},{5.6f,18.4f,5.61f,18.41f},{18.4f,5.6f,18.41f,5.61f}};
                for (float[] r : rays) c.drawLine(r[0] * s, r[1] * s, r[2] * s, r[3] * s, p);
            } else if (type == CROP) {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
                path.moveTo(8 * s, 5 * s); path.lineTo(8 * s, 15 * s); path.quadTo(8 * s, 16 * s, 9 * s, 16 * s); path.lineTo(19 * s, 16 * s);
                path.moveTo(5 * s, 8 * s); path.lineTo(15 * s, 8 * s); path.quadTo(16 * s, 8 * s, 16 * s, 9 * s); path.lineTo(16 * s, 19 * s);
                c.drawPath(path, p);
            }
            c.restore();
        }

        private void buildHourglass(float s) {
            path.moveTo(6.5f * s, 7 * s); path.lineTo(17.5f * s, 7 * s);
            path.moveTo(6.5f * s, 17 * s); path.lineTo(17.5f * s, 17 * s);
            path.moveTo(6 * s, 20 * s); path.lineTo(6 * s, 18 * s);
            path.cubicTo(6 * s, 14.5f * s, 9 * s, 12 * s, 12 * s, 12 * s);
            path.cubicTo(15 * s, 12 * s, 18 * s, 14.5f * s, 18 * s, 18 * s);
            path.lineTo(18 * s, 20 * s); path.lineTo(6 * s, 20 * s);
            path.moveTo(6 * s, 4 * s); path.lineTo(6 * s, 6 * s);
            path.cubicTo(6 * s, 9.5f * s, 9 * s, 12 * s, 12 * s, 12 * s);
            path.cubicTo(15 * s, 12 * s, 18 * s, 9.5f * s, 18 * s, 6 * s);
            path.lineTo(18 * s, 4 * s); path.lineTo(6 * s, 4 * s);
        }
    }
}
