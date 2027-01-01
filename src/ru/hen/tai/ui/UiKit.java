package ru.hen.tai.ui;

import ru.hen.tai.data.*;
import ru.hen.tai.ui.*;
import ru.hen.tai.screens.*;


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
                new int[]{0x00FFD54F, 0xFFFFD54F, ThemeManager.get().accent, 0x0000BFFF},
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
    public static int getTopInset(android.app.Activity act) {
        int res = 0;
        int id = act.getResources().getIdentifier("status_bar_height", "dimen", "android");
        if (id > 0) res = act.getResources().getDimensionPixelSize(id);
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            try {
                android.view.WindowInsets wi = act.getWindow().getDecorView().getRootWindowInsets();
                if (wi != null) {
                    Object dc = wi.getClass().getMethod("getDisplayCutout").invoke(wi);
                    if (dc != null) {
                        int safeTop = (Integer) dc.getClass().getMethod("getSafeInsetTop").invoke(dc);
                        if (safeTop > res) res = safeTop;
                    }
                }
            } catch (Exception ignored) {}
        }
        return res > 0 ? res : dp(act, 24);
    }

    public static int getBottomInset(Context c) {
        int id = c.getResources().getIdentifier("navigation_bar_height", "dimen", "android");
        return id > 0 ? c.getResources().getDimensionPixelSize(id) : 0;
    }

    public static void applyColorMode(android.app.Activity act) {
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            try {
                boolean wide = act.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE).getBoolean("nj_wide_color", true);
                act.getWindow().getClass().getMethod("setColorMode", int.class).invoke(act.getWindow(), wide ? 1 : 0);
            } catch (Exception ignored) {}
        }
    }

    public static class SquareCheckView extends View {
        public interface OnCheckChange { void onChanged(boolean checked); }
        private boolean checked = true;
        private OnCheckChange listener;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rf = new RectF();
        private final Path path = new Path();
        public SquareCheckView(Context c) {
            super(c);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            setOnClickListener(v -> { setChecked(!checked); if (listener != null) listener.onChanged(checked); });
        }
        public boolean isChecked() { return checked; }
        public void setChecked(boolean ch) { checked = ch; invalidate(); }
        public void setOnCheckChange(OnCheckChange l) { listener = l; }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), pad = dp(getContext(), 3), r = dp(getContext(), 5);
            rf.set(pad, pad, w - pad, h - pad);
            if (checked) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(ThemeManager.get().accent);
                c.drawRoundRect(rf, r, r, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(getContext(), 2.1f));
                p.setColor(Color.BLACK);
                path.reset();
                path.moveTo(w * 0.28f, h * 0.52f);
                path.lineTo(w * 0.44f, h * 0.68f);
                path.lineTo(w * 0.73f, h * 0.34f);
                c.drawPath(path, p);
            } else {
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFF1E1E1E);
                c.drawRoundRect(rf, r, r, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(getContext(), 1.5f));
                p.setColor(0xFF555555);
                c.drawRoundRect(rf, r, r, p);
            }
        }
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
        public static final int HEART = 1, HOURGLASS = 2, REFRESH = 3, SETTINGS = 4, BACK = 5, SUN = 6, CROP = 7, READ_MODE = 8, ROTATE = 9;
        private final int type;
        private int color = 0xFFDDDDDD;
        private boolean filled = false;
        private boolean outlineBlack = false;
        private float animT = 0f;
        private android.animation.ValueAnimator animator;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final Path animPath = new Path();
        private final PathMeasure pm = new PathMeasure();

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

        public void playAnim() {
            if (animator != null) animator.cancel();
            animator = android.animation.ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(type == HEART ? 460 : 380);
            animator.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
            animator.addUpdateListener(a -> { animT = (float) a.getAnimatedValue(); invalidate(); });
            animator.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator a) { animT = 0f; invalidate(); }
            });
            animator.start();
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float s = Math.min(w, h) / 24f;
            float pulse = (float) Math.sin(animT * Math.PI);
            c.save();
            c.translate((w - 24f * s) / 2f, (h - 24f * s) / 2f);
            path.reset();
            if (type == HEART) {
                path.moveTo(12f * s, 20.2f * s);
                path.lineTo(4.2f * s, 12.5f * s);
                path.cubicTo(1.5f * s, 9.7f * s, 3.6f * s, 4.8f * s, 7.6f * s, 4.8f * s);
                path.cubicTo(9.8f * s, 4.8f * s, 11.2f * s, 6.0f * s, 12f * s, 7.3f * s);
                path.cubicTo(12.8f * s, 6.0f * s, 14.2f * s, 4.8f * s, 16.4f * s, 4.8f * s);
                path.cubicTo(20.4f * s, 4.8f * s, 22.5f * s, 9.7f * s, 19.8f * s, 12.5f * s);
                path.close();
                if (outlineBlack) {
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3.4f * s); p.setColor(Color.BLACK);
                    c.drawPath(path, p);
                }
                if (animT > 0.01f && animT < 0.99f) {
                    pm.setPath(path, false);
                    float len = pm.getLength(), half = len * 0.5f;
                    animPath.reset();
                    if (animT < 0.5f) {
                        float k = animT * 2f;
                        pm.getSegment(half * k, half, animPath, true);
                        pm.getSegment(half, len - half * k, animPath, true);
                    } else {
                        float k = (animT - 0.5f) * 2f;
                        pm.getSegment(half * (1f - k), half, animPath, true);
                        pm.getSegment(half, half + half * k, animPath, true);
                    }
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.1f * s); p.setColor(color);
                    c.drawPath(animPath, p);
                } else {
                    p.setStyle(filled ? Paint.Style.FILL : Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
                    c.drawPath(path, p);
                }
            } else if (type == HOURGLASS) {
                buildHourglass(s);
                if (outlineBlack) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3.8f * s); p.setColor(Color.BLACK); c.drawPath(path, p); }
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.1f * s); p.setColor(color); c.drawPath(path, p);
            } else if (type == REFRESH) {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
                RectF r = new RectF(4 * s, 4 * s, 20 * s, 20 * s);
                c.drawArc(r, 200, 140, false, p); c.drawLine(4 * s, 5 * s, 4 * s, 9 * s, p); c.drawLine(4 * s, 9 * s, 8 * s, 9 * s, p);
                c.drawArc(r, 20, 140, false, p); c.drawLine(20 * s, 19 * s, 20 * s, 15 * s, p); c.drawLine(20 * s, 15 * s, 16 * s, 15 * s, p);
            } else if (type == SETTINGS) {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
                c.drawCircle(12 * s, 12 * s, 3.2f * s, p);
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4.0;
                    c.drawLine((float)(12 + Math.cos(a) * 6.5) * s, (float)(12 + Math.sin(a) * 6.5) * s, (float)(12 + Math.cos(a) * 9.2) * s, (float)(12 + Math.sin(a) * 9.2) * s, p);
                }
                c.drawCircle(12 * s, 12 * s, 6.8f * s, p);
            } else if (type == BACK) {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
                c.drawLine(5 * s, 12 * s, 19 * s, 12 * s, p); c.drawLine(5 * s, 12 * s, 11 * s, 18 * s, p); c.drawLine(5 * s, 12 * s, 11 * s, 6 * s, p);
            } else if (type == SUN) {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
                c.drawCircle(12 * s, 12 * s, (4f - 0.4f * pulse) * s, p);
                float r1 = (8.4f + 0.6f * pulse) * s;
                float r2 = (8.45f + 3.1f * pulse) * s;
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4.0;
                    float cs = (float) Math.cos(a), sn = (float) Math.sin(a);
                    c.drawLine(12 * s + cs * r1, 12 * s + sn * r1, 12 * s + cs * r2, 12 * s + sn * r2, p);
                }
            } else if (type == CROP) {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
                float off = 2.4f * pulse * s;
                path.moveTo(7 * s - off, 3.5f * s - off); path.lineTo(7 * s - off, 16 * s - off);
                path.quadTo(7 * s - off, 17 * s - off, 8 * s - off, 17 * s - off); path.lineTo(20.5f * s - off, 17 * s - off);
                path.moveTo(3.5f * s + off, 7 * s + off); path.lineTo(16 * s + off, 7 * s + off);
                path.quadTo(17 * s + off, 7 * s + off, 17 * s + off, 8 * s + off); path.lineTo(17 * s + off, 20.5f * s + off);
                c.drawPath(path, p);
            } else if (type == READ_MODE) {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
                c.drawRoundRect(new RectF(3.5f * s, 4.5f * s, 20.5f * s, 19.5f * s), 2f * s, 2f * s, p);
                c.drawLine(12 * s, 4.5f * s, 12 * s, 19.5f * s, p);
                float fx = (16.5f - 9f * animT) * s;
                c.drawLine(fx, 8 * s, fx, 16 * s, p);
                c.drawLine(16.5f * s, 12 * s, 13.8f * s, 12 * s, p);
                c.drawLine(15.2f * s, 10.6f * s, 13.8f * s, 12 * s, p);
                c.drawLine(15.2f * s, 13.4f * s, 13.8f * s, 12 * s, p);
            } else if (type == ROTATE) {
                c.save();
                c.rotate(360f * animT, 12 * s, 12 * s);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
                RectF r = new RectF(4.2f * s, 4.2f * s, 19.8f * s, 19.8f * s);
                c.drawArc(r, -55, 285, false, p);
                c.drawLine(19.8f * s, 4.5f * s, 19.8f * s, 9.8f * s, p);
                c.drawLine(19.8f * s, 9.8f * s, 14.5f * s, 9.8f * s, p);
                c.restore();
            }
            c.restore();
        }

        private void buildHourglass(float s) {
            path.moveTo(6.5f * s, 7 * s); path.lineTo(17.5f * s, 7 * s); path.moveTo(6.5f * s, 17 * s); path.lineTo(17.5f * s, 17 * s);
            path.moveTo(6 * s, 20 * s); path.lineTo(6 * s, 18 * s); path.cubicTo(6 * s, 14.5f * s, 9 * s, 12 * s, 12 * s, 12 * s);
            path.cubicTo(15 * s, 12 * s, 18 * s, 14.5f * s, 18 * s, 18 * s); path.lineTo(18 * s, 20 * s); path.lineTo(6 * s, 20 * s);
            path.moveTo(6 * s, 4 * s); path.lineTo(6 * s, 6 * s); path.cubicTo(6 * s, 9.5f * s, 9 * s, 12 * s, 12 * s, 12 * s);
            path.cubicTo(15 * s, 12 * s, 18 * s, 9.5f * s, 18 * s, 6 * s); path.lineTo(18 * s, 4 * s); path.lineTo(6 * s, 4 * s);
        }
    }
}