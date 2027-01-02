package ru.hen.tai.ui;

import ru.hen.tai.data.*;
import ru.hen.tai.ui.*;
import ru.hen.tai.screens.*;


import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.View;

public class UiKit {
    public static int getExtColor(String ext) {
        if (ext == null) return 0xFFABB2BF;
        String e = ext.toLowerCase();
        if ("zip".equals(e)||"7z".equals(e)||"rar".equals(e)||"tar".equals(e)||"gz".equals(e)||"xz".equals(e)||"zst".equals(e)) return 0xFFE5C07B;
        if ("cbz".equals(e)||"cbr".equals(e)||"cb7".equals(e)||"cbt".equals(e)) return 0xFFD19A66;
        if ("iso".equals(e)||"img".equals(e)||"dmg".equals(e)||"vhd".equals(e)) return 0xFFBE5046;
        if ("jpg".equals(e)||"jpeg".equals(e)||"png".equals(e)||"bmp".equals(e)||"tiff".equals(e)||"gif".equals(e)) return 0xFF61AFEF;
        if ("webp".equals(e)||"avif".equals(e)||"heic".equals(e)||"jxl".equals(e)) return 0xFF56B6C2;
        if ("svg".equals(e)||"eps".equals(e)||"ai".equals(e)||"cdr".equals(e)) return 0xFF3898EC;
        if ("psd".equals(e)||"xcf".equals(e)||"raw".equals(e)||"cr2".equals(e)||"nef".equals(e)||"arw".equals(e)) return 0xFF4E78A0;
        if ("mp4".equals(e)||"mkv".equals(e)||"avi".equals(e)||"mov".equals(e)||"webm".equals(e)||"flv".equals(e)||"wmv".equals(e)) return 0xFFC678DD;
        if ("mp3".equals(e)||"aac".equals(e)||"ogg".equals(e)||"opus".equals(e)||"wma".equals(e)) return 0xFF98C379;
        if ("flac".equals(e)||"wav".equals(e)||"alac".equals(e)||"ape".equals(e)) return 0xFF50A14F;
        if ("pdf".equals(e)||"djvu".equals(e)||"exe".equals(e)||"msi".equals(e)||"apk".equals(e)||"appimage".equals(e)||"deb".equals(e)||"rpm".equals(e)) return 0xFFE06C75;
        if ("doc".equals(e)||"docx".equals(e)||"odt".equals(e)||"rtf".equals(e)) return 0xFF7DAEA3;
        if ("xls".equals(e)||"xlsx".equals(e)||"ods".equals(e)||"csv".equals(e)) return 0xFF89B482;
        if ("epub".equals(e)||"fb2".equals(e)||"mobi".equals(e)||"azw3".equals(e)) return 0xFFD8A657;
        if ("json".equals(e)||"xml".equals(e)||"yaml".equals(e)||"yml".equals(e)||"toml".equals(e)||"ini".equals(e)||"cfg".equals(e)) return 0xFF828997;
        if ("py".equals(e)||"js".equals(e)||"ts".equals(e)||"html".equals(e)||"css".equals(e)||"cpp".equals(e)||"sh".equals(e)||"bat".equals(e)) return 0xFF7FBBB3;
        return 0xFFABB2BF;
    }
    public static int brightenColor(int col) {
        float[] hsv = new float[3];
        Color.colorToHSV(col, hsv);
        hsv[1] = Math.min(1f, hsv[1] * 1.25f);
        hsv[2] = Math.min(1f, Math.max(0.92f, hsv[2] * 1.35f));
        return Color.HSVToColor(255, hsv);
    }
    public static void styleFormatBadge(android.widget.TextView tv, String ext) {
        int col = brightenColor(getExtColor(ext));
        tv.setText(ext);
        tv.setTextColor(col);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setBackground(boxBg(0xE6000000, 0, 0, dp(tv.getContext(), 3)));
    }
    public static android.widget.TextView button(Context ctx, String text, int style) {
        // style: 0=Filled(Accent), 1=Outlined, 2=Tonal, 3=Danger
        ThemeManager.Scheme sc = ThemeManager.get();
        android.widget.TextView b = new android.widget.TextView(ctx);
        b.setText(text); b.setTextSize(13f); b.setGravity(android.view.Gravity.CENTER);
        int bg = sc.accent, fg = android.graphics.Color.BLACK, st = 0;
        if (style == 1) { bg = 0xFF1E1E1E; fg = 0xFFDDDDDD; st = sc.stroke; }
        else if (style == 2) { bg = 0xFF2C2C2C; fg = 0xFFEEEEEE; }
        else if (style == 3) { bg = 0xFFD32F2F; fg = android.graphics.Color.WHITE; }
        if (style == 0 || style == 3) b.setTypeface(null, android.graphics.Typeface.BOLD);
        b.setTextColor(fg);
        b.setBackground(boxBg(bg, st, st != 0 ? 1 : 0, dp(ctx, 7)));
        b.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10));
        return b;
    }
    public static void showConfirmDialog(Context ctx, String titleStr, String msgStr, String okText, boolean danger, final Runnable onOk) {
        final android.app.Dialog dlg = new android.app.Dialog(ctx);
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        if (dlg.getWindow() != null) dlg.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        android.widget.LinearLayout box = new android.widget.LinearLayout(ctx);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setBackground(boxBg(0xFF1E1E1E, ThemeManager.get().stroke, 1, dp(ctx, 10)));
        int p = dp(ctx, 16); box.setPadding(p, p, p, p);
        android.widget.TextView tvTitle = new android.widget.TextView(ctx);
        tvTitle.setText(titleStr); tvTitle.setTextColor(android.graphics.Color.WHITE);
        tvTitle.setTextSize(15f); tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        tvTitle.setPadding(0, 0, 0, dp(ctx, 8)); box.addView(tvTitle);
        if (msgStr != null && !msgStr.isEmpty()) {
            android.widget.TextView tvMsg = new android.widget.TextView(ctx);
            tvMsg.setText(msgStr); tvMsg.setTextColor(0xFFBBBBBB); tvMsg.setTextSize(13f);
            tvMsg.setPadding(0, 0, 0, dp(ctx, 14)); box.addView(tvMsg);
        }
        android.widget.LinearLayout btns = new android.widget.LinearLayout(ctx);
        android.widget.TextView bCancel = button(ctx, "Отмена", 2);
        bCancel.setOnClickListener(v -> dlg.dismiss());
        android.widget.TextView bOk = button(ctx, okText, danger ? 3 : 0);
        bOk.setOnClickListener(v -> { dlg.dismiss(); if (onOk != null) onOk.run(); });
        btns.addView(bCancel, new android.widget.LinearLayout.LayoutParams(0, -2, 1f));
        android.widget.LinearLayout.LayoutParams olp = new android.widget.LinearLayout.LayoutParams(0, -2, 1f);
        olp.leftMargin = dp(ctx, 8); btns.addView(bOk, olp);
        box.addView(btns); dlg.setContentView(box);
        if (dlg.getWindow() != null) dlg.getWindow().setLayout((int)(ctx.getResources().getDisplayMetrics().widthPixels * 0.86f), -2);
        dlg.show();
    }
    public static void toast(Context ctx, String msg) { android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_SHORT).show(); }
    public static void showLongToast(final Context ctx, final String msg, final int durationMs) {
        final android.app.Activity act = (ctx instanceof android.app.Activity) ? (android.app.Activity) ctx : null;
        final android.view.ViewGroup decor = (act != null && act.getWindow() != null) ? (android.view.ViewGroup) act.getWindow().getDecorView() : null;
        if (decor == null) {
            android.widget.Toast.makeText(ctx.getApplicationContext(), msg, android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        final android.widget.LinearLayout banner = new android.widget.LinearLayout(ctx);
        banner.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        banner.setGravity(android.view.Gravity.CENTER_VERTICAL);
        banner.setBackground(boxBg(0xF21C1C22, ThemeManager.get().accent, dp(ctx, 1.2f), dp(ctx, 12)));
        int p = dp(ctx, 14);
        banner.setPadding(p, dp(ctx, 11), p, dp(ctx, 11));
        android.widget.TextView tv = bodyText(ctx, msg);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(13.5f);
        banner.addView(tv, new android.widget.LinearLayout.LayoutParams(0, -2, 1f));

        android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(-1, -2, android.view.Gravity.BOTTOM);
        int m = dp(ctx, 12);
        lp.setMargins(m, 0, m, m + getBottomInset(ctx));
        banner.setAlpha(0f);
        banner.setTranslationY(dp(ctx, 20));
        decor.addView(banner, lp);
        banner.animate().alpha(1f).translationY(0f).setDuration(220).start();

        final Runnable dismiss = () -> {
            if (banner.getParent() == decor) {
                banner.animate().alpha(0f).translationY(dp(ctx, 16)).setDuration(220).withEndAction(() -> {
                    if (banner.getParent() == decor) decor.removeView(banner);
                }).start();
            }
        };
        banner.setOnClickListener(v -> dismiss.run());
        banner.postDelayed(dismiss, durationMs);
    }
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

    public static void applyColorMode(android.app.Activity act) { applyColorMode(act, act.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE).getBoolean("nj_wide_color", true)); }
    public static void applyColorMode(android.app.Activity act, boolean wide) {
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            try {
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
                p.setStyle(Paint.Style.FILL); p.setColor(ThemeManager.get().accent);
                c.drawRoundRect(rf, r, r, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(getContext(), 2.2f)); p.setColor(Color.BLACK);
                path.reset();
                path.moveTo(w * 0.27f, h * 0.52f);
                path.lineTo(w * 0.44f, h * 0.69f);
                path.lineTo(w * 0.74f, h * 0.33f);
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
        public static final int HEART = 1, HOURGLASS = 2, REFRESH = 3, SETTINGS = 4, BACK = 5, SUN = 6, CROP = 7, READ_MODE = 8, ROTATE = 9, TRASH = 10, INFO = 11, MENU = 12, TAG = 13, FOLDER_PLUS = 14, EYE = 15, VIEW_MODE = 16, SORT = 17, SEARCH = 18, COPY = 19, MOVE = 20, SHARE = 21, EDIT = 22, LINK = 23, CHECK_ALL = 24, EYE_OFF = 25;
        private final int type;
        private int color = 0xFFDDDDDD;
        private boolean filled = false;
        private boolean outlineBlack = false;
        public boolean altMode = false;
        private float animT = 0f;
        private long animStart = 0L, animDur = 380L;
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
            animStart = android.os.SystemClock.uptimeMillis();
            animDur = (type == HEART) ? 460L : 380L;
            animT = 0.01f;
            postInvalidateOnAnimation();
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
                float sc = 1f;
                if (animStart > 0L) {
                    if (animT < 0.38f) sc = 1f + 0.85f * (animT / 0.38f);
                    else if (animT < 0.74f) sc = 1.85f - 1.05f * ((animT - 0.38f) / 0.36f);
                    else sc = 0.80f + 0.20f * ((animT - 0.74f) / 0.26f);
                }
                c.save();
                c.scale(sc, sc, 12f * s, 12.5f * s);
                path.moveTo(12f * s, 20.2f * s);
                path.lineTo(4.2f * s, 12.5f * s);
                path.cubicTo(1.5f * s, 9.7f * s, 3.6f * s, 4.8f * s, 7.6f * s, 4.8f * s);
                path.cubicTo(9.8f * s, 4.8f * s, 11.2f * s, 6.0f * s, 12f * s, 7.3f * s);
                path.cubicTo(12.8f * s, 6.0f * s, 14.2f * s, 4.8f * s, 16.4f * s, 4.8f * s);
                path.cubicTo(20.4f * s, 4.8f * s, 22.5f * s, 9.7f * s, 19.8f * s, 12.5f * s);
                path.close();
                if (outlineBlack) {
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3.6f * s); p.setColor(Color.BLACK);
                    c.drawPath(path, p);
                }
                if (filled) {
                    p.setStyle(Paint.Style.FILL); p.setColor(color);
                    c.drawPath(path, p);
                }
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
                c.drawPath(path, p);
                c.restore();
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
                RectF r = new RectF(4.5f * s, 4.5f * s, 19.5f * s, 19.5f * s);
                c.drawArc(r, 0f, 275f, false, p);
                c.drawLine(12.6f * s, 4.5f * s, 9.6f * s, 2.2f * s, p);
                c.drawLine(12.6f * s, 4.5f * s, 9.8f * s, 7.2f * s, p);
                c.restore();
            } else if(type == INFO){
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
            c.drawCircle(12 * s, 12 * s, (8.5f + 1.6f * pulse) * s, p);
            c.drawLine(12 * s, (11f + 0.6f * pulse) * s, 12 * s, 16 * s, p);
            c.drawCircle(12 * s, (8f - 1.8f * pulse) * s, (0.8f + 0.5f * pulse) * s, p);
        }else if(type == MENU){
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
            float dx = 2.2f * pulse * s;
            c.drawLine((4 + dx) * s, 6 * s, 20 * s, 6 * s, p);
            c.drawLine(4 * s, 12 * s, (20 - dx) * s, 12 * s, p);
            c.drawLine((4 + dx) * s, 18 * s, 20 * s, 18 * s, p);
        }else if(type == TAG){
            c.save(); c.rotate(-14f * pulse, 12 * s, 12 * s);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
            path.moveTo(12 * s, 3 * s); path.lineTo(20 * s, 11 * s); path.lineTo(11 * s, 20 * s); path.lineTo(3 * s, 12 * s); path.lineTo(3 * s, 3 * s); path.close();
            c.drawPath(path, p); c.drawCircle(7.5f * s, 7.5f * s, 1.2f * s, p);
            c.restore();
        }else if(type == FOLDER_PLUS){
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
            path.moveTo(3 * s, 6 * s); path.lineTo(9 * s, 6 * s); path.lineTo(11 * s, 8 * s); path.lineTo(21 * s, 8 * s); path.lineTo(21 * s, 19 * s); path.lineTo(3 * s, 19 * s); path.close();
            c.drawPath(path, p);
            float ps = 1f + 0.35f * pulse;
            c.save(); c.scale(ps, ps, 12 * s, 13.5f * s);
            c.drawLine(12 * s, 11 * s, 12 * s, 16 * s, p); c.drawLine(9.5f * s, 13.5f * s, 14.5f * s, 13.5f * s, p);
            c.restore();
        }else if(type == EYE){
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
            float lid = 5.5f * (1f - 0.55f * pulse);
            path.moveTo(2.5f * s, 12 * s); path.quadTo(12 * s, (12 - lid * 2f) * s, 21.5f * s, 12 * s);
            path.quadTo(12 * s, (12 + lid * 2f) * s, 2.5f * s, 12 * s);
            c.drawPath(path, p); c.drawCircle(12 * s, 12 * s, 2.6f * s, p);
        }else if(type == VIEW_MODE){
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
            float g = 1.2f * pulse * s;
            if (!altMode) {
                c.drawRoundRect(new RectF(4 * s - g, 4 * s - g, 10.5f * s, 10.5f * s), 1.5f * s, 1.5f * s, p);
                c.drawRoundRect(new RectF(13.5f * s, 4 * s - g, 20 * s + g, 10.5f * s), 1.5f * s, 1.5f * s, p);
                c.drawRoundRect(new RectF(4 * s - g, 13.5f * s, 10.5f * s, 20 * s + g), 1.5f * s, 1.5f * s, p);
                c.drawRoundRect(new RectF(13.5f * s, 13.5f * s, 20 * s + g, 20 * s + g), 1.5f * s, 1.5f * s, p);
            } else {
                c.drawRoundRect(new RectF(4 * s - g, 4.5f * s - g, 20 * s + g, 10.5f * s), 1.5f * s, 1.5f * s, p);
                c.drawRoundRect(new RectF(4 * s - g, 13.5f * s, 20 * s + g, 19.5f * s + g), 1.5f * s, 1.5f * s, p);
            }
        }else if(type == SORT){
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
            float dy = 2.2f * pulse * s;
            c.drawLine(7 * s, (5 - dy) * s, 7 * s, (19 - dy) * s, p); c.drawLine(4 * s, (8 - dy) * s, 7 * s, (5 - dy) * s, p); c.drawLine(10 * s, (8 - dy) * s, 7 * s, (5 - dy) * s, p);
            c.drawLine(17 * s, (5 + dy) * s, 17 * s, (19 + dy) * s, p); c.drawLine(14 * s, (16 + dy) * s, 17 * s, (19 + dy) * s, p); c.drawLine(20 * s, (16 + dy) * s, 17 * s, (19 + dy) * s, p);
        }else if(type == SEARCH){
            c.save(); float sc = 1f + 0.18f * pulse; c.scale(sc, sc, 11 * s, 11 * s);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
            c.drawCircle(10.5f * s, 10.5f * s, 6.2f * s, p); c.drawLine(15.2f * s, 15.2f * s, 20 * s, 20 * s, p);
            c.restore();
        }else if(type == COPY){
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
            float sh = 1.6f * pulse * s;
            c.drawRoundRect(new RectF(8 * s + sh, 8 * s + sh, 19 * s + sh, 19 * s + sh), 2f * s, 2f * s, p);
            path.moveTo(16 * s - sh, 8 * s - sh); path.lineTo(16 * s - sh, 5 * s - sh); path.lineTo(5 * s - sh, 5 * s - sh); path.lineTo(5 * s - sh, 16 * s - sh); path.lineTo(8 * s - sh, 16 * s - sh);
            c.drawPath(path, p);
        }else if(type == MOVE){
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
            float sh = 2.5f * pulse * s;
            c.drawLine(4 * s, 12 * s, (19 + sh) * s, 12 * s, p);
            c.drawLine((14 + sh) * s, 7 * s, (19 + sh) * s, 12 * s, p);
            c.drawLine((14 + sh) * s, 17 * s, (19 + sh) * s, 12 * s, p);
        }else if(type == SHARE){
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
            c.drawCircle(6 * s, 12 * s, 2.5f * s, p); c.drawCircle(18 * s, 6 * s, 2.5f * s, p); c.drawCircle(18 * s, 18 * s, 2.5f * s, p);
            c.drawLine(8.2f * s, 10.9f * s, 15.8f * s, 7.1f * s, p); c.drawLine(8.2f * s, 13.1f * s, 15.8f * s, 16.9f * s, p);
        }else if(type == EDIT){
            c.save(); c.rotate(-12f * pulse, 12 * s, 12 * s);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
            path.moveTo(4 * s, 20 * s); path.lineTo(8 * s, 19 * s); path.lineTo(19 * s, 8 * s); path.lineTo(16 * s, 5 * s); path.lineTo(5 * s, 16 * s); path.close();
            c.drawPath(path, p); c.restore();
        }else if(type == LINK){
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
            c.drawArc(new RectF(3.5f * s, 8.5f * s, 12.5f * s, 15.5f * s), 70f, 220f, false, p);
            c.drawArc(new RectF(11.5f * s, 8.5f * s, 20.5f * s, 15.5f * s), -110f, 220f, false, p);
            c.drawLine(8.5f * s, 12 * s, 15.5f * s, 12 * s, p);
        }else if(type == CHECK_ALL){
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
            c.drawLine(4 * s, 12.5f * s, 8.5f * s, 17 * s, p); c.drawLine(8.5f * s, 17 * s, 18 * s, 7.5f * s, p);
            c.drawLine(11 * s, 12.5f * s, 13.5f * s, 15 * s, p); c.drawLine(13.5f * s, 15 * s, 21 * s, 7.5f * s, p);
        }else if(type == EYE_OFF){
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
            path.moveTo(2.5f * s, 12 * s); path.quadTo(12 * s, 1 * s, 21.5f * s, 12 * s);
            path.quadTo(12 * s, 23 * s, 2.5f * s, 12 * s);
            c.drawPath(path, p); c.drawCircle(12 * s, 12 * s, 2.5f * s, p);
            float ext = 2.2f * pulse * s;
            c.drawLine((4 - ext) * s, (4 - ext) * s, (20 + ext) * s, (20 + ext) * s, p);
        }else if(type == TRASH){
                float lidAng = (animStart > 0L) ? (-36f * (float) Math.sin(animT * Math.PI)) : 0f;
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f * s); p.setColor(color);
                c.save(); c.rotate(lidAng, 4.5f * s, 7f * s);
                c.drawLine(4f * s, 7f * s, 20f * s, 7f * s, p);
                c.drawLine(9.5f * s, 7f * s, 9.5f * s, 4.5f * s, p);
                c.drawLine(9.5f * s, 4.5f * s, 14.5f * s, 4.5f * s, p);
                c.drawLine(14.5f * s, 4.5f * s, 14.5f * s, 7f * s, p);
                c.restore();
                c.drawLine(10f * s, 11f * s, 10f * s, 17f * s, p);
                c.drawLine(14f * s, 11f * s, 14f * s, 17f * s, p);
                path.moveTo(5.5f * s, 7f * s); path.lineTo(6.5f * s, 19f * s);
                path.quadTo(6.6f * s, 20.5f * s, 8.2f * s, 20.5f * s); path.lineTo(15.8f * s, 20.5f * s);
                path.quadTo(17.4f * s, 20.5f * s, 17.5f * s, 19f * s); path.lineTo(18.5f * s, 7f * s);
                c.drawPath(path, p);
            }
            if (animStart > 0L) {
                float el = (android.os.SystemClock.uptimeMillis() - animStart) / (float) animDur;
                if (el >= 1f) { animStart = 0L; animT = 0f; }
                else {
                    float x = Math.max(0f, Math.min(1f, el));
                    animT = x < 0.5f ? 2f * x * x : 1f - (float) Math.pow(-2f * x + 2f, 2) / 2f;
                    postInvalidateOnAnimation();
                }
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

    public static android.widget.TextView titleText(Context ctx, String text) {
        android.widget.TextView tv = new android.widget.TextView(ctx);
        tv.setText(text); tv.setTextColor(Color.WHITE); tv.setTextSize(15f);
        tv.setTypeface(null, Typeface.BOLD);
        return tv;
    }

    public static android.widget.TextView bodyText(Context ctx, String text) {
        android.widget.TextView tv = new android.widget.TextView(ctx);
        tv.setText(text); tv.setTextColor(0xFFCCCCCC); tv.setTextSize(13f);
        return tv;
    }

    public static android.widget.TextView captionText(Context ctx, String text) {
        android.widget.TextView tv = new android.widget.TextView(ctx);
        tv.setText(text); tv.setTextColor(0xFF8E8E93); tv.setTextSize(11.5f);
        return tv;
    }

    public static android.widget.EditText input(Context ctx, String hint) {
        final android.widget.EditText e = new android.widget.EditText(ctx);
        e.setHint(hint); e.setHintTextColor(0xFF777777); e.setTextColor(Color.WHITE);
        e.setTextSize(13f); e.setSingleLine(true);
        e.setBackground(boxBg(0xFF141414, ThemeManager.get().stroke, 1, dp(ctx, 7)));
        int p = dp(ctx, 10); e.setPadding(p, p, p, p);
        e.setOnFocusChangeListener((v, f) -> e.setBackground(boxBg(0xFF141414, f ? ThemeManager.get().accent : ThemeManager.get().stroke, 1, dp(ctx, 7))));
        return e;
    }

    public static android.widget.TextView fab(Context ctx, String iconText) {
        android.widget.TextView f = new android.widget.TextView(ctx);
        f.setText(iconText); f.setTextColor(Color.BLACK); f.setTextSize(20f);
        f.setTypeface(null, Typeface.BOLD); f.setGravity(android.view.Gravity.CENTER);
        f.setBackground(boxBg(ThemeManager.get().accent, 0x44000000, dp(ctx, 1), dp(ctx, 28)));
        if (android.os.Build.VERSION.SDK_INT >= 21) f.setElevation(dp(ctx, 6));
        return f;
    }

    public static android.widget.TextView chip(Context ctx, String label, boolean active) {
        ThemeManager.Scheme sc = ThemeManager.get();
        android.widget.TextView tv = new android.widget.TextView(ctx);
        tv.setText(label); tv.setTextSize(12f);
        tv.setBackground(boxBg(active ? sc.accent : 0xFF252525, active ? sc.accent : sc.stroke, 1, dp(ctx, 14)));
        tv.setTextColor(active ? Color.BLACK : 0xFFEEEEEE);
        if (active) tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(dp(ctx, 10), dp(ctx, 5), dp(ctx, 10), dp(ctx, 5));
        return tv;
    }

    public static android.widget.TextView badge(Context ctx, String text, int color) {
        android.widget.TextView tv = new android.widget.TextView(ctx);
        tv.setText(text); tv.setTextColor(color); tv.setTextSize(10.5f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setBackground(boxBg(0xCC000000, color, 1, dp(ctx, 4)));
        tv.setPadding(dp(ctx, 5), dp(ctx, 2), dp(ctx, 5), dp(ctx, 2));
        return tv;
    }

    public static android.widget.LinearLayout card(Context ctx) {
        ThemeManager.Scheme sc = ThemeManager.get();
        android.widget.LinearLayout l = new android.widget.LinearLayout(ctx);
        l.setOrientation(android.widget.LinearLayout.VERTICAL);
        l.setBackground(boxBg(0xFF1A1A1E, sc.stroke, 1, dp(ctx, 10)));
        int p = dp(ctx, 12); l.setPadding(p, p, p, p);
        return l;
    }

    public static View divider(Context ctx) {
        View v = new View(ctx);
        v.setBackgroundColor(0xFF2C2C30);
        return v;
    }

    public static android.widget.LinearLayout emptyState(Context ctx, String title, String subtitle) {
        android.widget.LinearLayout box = new android.widget.LinearLayout(ctx);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setGravity(android.view.Gravity.CENTER);
        int p = dp(ctx, 24); box.setPadding(p, p, p, p);
        android.widget.TextView t1 = titleText(ctx, title);
        t1.setGravity(android.view.Gravity.CENTER);
        box.addView(t1);
        if (subtitle != null && !subtitle.isEmpty()) {
            android.widget.TextView t2 = captionText(ctx, subtitle);
            t2.setGravity(android.view.Gravity.CENTER);
            t2.setPadding(0, dp(ctx, 6), 0, 0);
            box.addView(t2);
        }
        return box;
    }

    public static class MorphSquareLoader extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        public MorphSquareLoader(Context c) { super(c); p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); }
        @Override protected void onDraw(Canvas canvas) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            float s = Math.min(cx, cy) * 0.65f;
            if (s <= 0f) { postInvalidateOnAnimation(); return; }
            p.setColor(ThemeManager.get().accent);
            p.setStrokeWidth(Math.max(dp(getContext(), 2.5f), s * 0.18f));
            float t = (android.os.SystemClock.uptimeMillis() % 2000L) / 2000f;
            float wave = (float) ((Math.sin(t * Math.PI * 2) + 1f) / 2f);
            canvas.save();
            canvas.rotate(t * 360f, cx, cy);
            r.set(cx - s, cy - s, cx + s, cy + s);
            float corner = s * wave;
            canvas.drawRoundRect(r, corner, corner, p);
            canvas.restore();
            postInvalidateOnAnimation();
        }
    }

    public static View spinner(Context ctx) {
        return new MorphSquareLoader(ctx);
    }

    public static void showSnackbar(android.view.ViewGroup parent, String text, String actionText, final Runnable onAction) {
        final android.widget.LinearLayout bar = new android.widget.LinearLayout(parent.getContext());
        bar.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        bar.setGravity(android.view.Gravity.CENTER_VERTICAL);
        bar.setBackground(boxBg(0xF0222226, ThemeManager.get().stroke, 1, dp(parent.getContext(), 8)));
        int p = dp(parent.getContext(), 12); bar.setPadding(p, dp(parent.getContext(), 9), p, dp(parent.getContext(), 9));
        bar.addView(bodyText(parent.getContext(), text), new android.widget.LinearLayout.LayoutParams(0, -2, 1f));
        if (actionText != null && onAction != null) {
            android.widget.TextView actBtn = new android.widget.TextView(parent.getContext());
            actBtn.setText(actionText); actBtn.setTextColor(ThemeManager.get().accent);
            actBtn.setTextSize(13f); actBtn.setTypeface(null, Typeface.BOLD);
            actBtn.setPadding(dp(parent.getContext(), 10), 0, 0, 0);
            actBtn.setOnClickListener(v -> { parent.removeView(bar); onAction.run(); });
            bar.addView(actBtn);
        }
        android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(-1, -2, android.view.Gravity.BOTTOM);
        int m = dp(parent.getContext(), 12); lp.setMargins(m, 0, m, m + getBottomInset(parent.getContext()));
        parent.addView(bar, lp);
        bar.postDelayed(() -> { if (bar.getParent() == parent) parent.removeView(bar); }, 3200);
    }

    public interface OnInputSubmit { void onSubmit(String text); }

    public static void showInputDialog(Context ctx, String titleStr, String initialValue, String hint, String okText, final OnInputSubmit onOk) {
        final android.app.Dialog dlg = new android.app.Dialog(ctx);
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        if (dlg.getWindow() != null) dlg.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        android.widget.LinearLayout box = new android.widget.LinearLayout(ctx);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setBackground(boxBg(0xFF1E1E1E, ThemeManager.get().stroke, 1, dp(ctx, 10)));
        int p = dp(ctx, 16); box.setPadding(p, p, p, p);
        android.widget.TextView tvTitle = titleText(ctx, titleStr);
        tvTitle.setPadding(0, 0, 0, dp(ctx, 10));
        box.addView(tvTitle);
        final android.widget.EditText inp = input(ctx, hint);
        if (initialValue != null) { inp.setText(initialValue); inp.setSelection(initialValue.length()); }
        android.widget.LinearLayout.LayoutParams ilp = new android.widget.LinearLayout.LayoutParams(-1, -2);
        ilp.bottomMargin = dp(ctx, 14);
        box.addView(inp, ilp);
        android.widget.LinearLayout btns = new android.widget.LinearLayout(ctx);
        android.widget.TextView bCancel = button(ctx, "Отмена", 2);
        bCancel.setOnClickListener(v -> dlg.dismiss());
        android.widget.TextView bOk = button(ctx, okText, 0);
        bOk.setOnClickListener(v -> { dlg.dismiss(); if (onOk != null) onOk.onSubmit(inp.getText().toString().trim()); });
        btns.addView(bCancel, new android.widget.LinearLayout.LayoutParams(0, -2, 1f));
        android.widget.LinearLayout.LayoutParams olp = new android.widget.LinearLayout.LayoutParams(0, -2, 1f);
        olp.leftMargin = dp(ctx, 8);
        btns.addView(bOk, olp);
        box.addView(btns);
        dlg.setContentView(box);
        if (dlg.getWindow() != null) dlg.getWindow().setLayout((int)(ctx.getResources().getDisplayMetrics().widthPixels * 0.88f), -2);
        dlg.show();
    }

    public static void attachPressAnim(final View v) {
        if (v == null || Boolean.TRUE.equals(v.getTag(0x7f090001)) || v.getTag(0x7f090002) != null || v.getTag(0x7f090002) != null || v.getTag(0x7f090002) != null) return;
        v.setTag(0x7f090001, Boolean.TRUE);
        v.setOnTouchListener((view, ev) -> {
            int a = ev.getActionMasked();
            if (a == android.view.MotionEvent.ACTION_DOWN) {
                view.animate().cancel();
                if (view.getBackground() != null) view.getBackground().setColorFilter(0x44FFFFFF, android.graphics.PorterDuff.Mode.SRC_ATOP);
                view.animate().scaleX(0.89f).scaleY(0.89f).setDuration(70).start();
            } else if (a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL) {
                view.animate().cancel();
                if (view.getBackground() != null) view.getBackground().clearColorFilter();
                view.animate().scaleX(1f).scaleY(1f).setInterpolator(new android.view.animation.OvershootInterpolator(1.6f)).setDuration(160).start();
            }
            return false;
        });
    }

    public static void applyGlobalPressAnim(View root) {
        if (root == null) return;
        String cls = root.getClass().getName();
        if (cls.contains("TileView") || cls.contains("ZoomLayout") || cls.contains("SwipeDeckView") || cls.contains("MorphIconSwitch") || cls.contains("SquareCheckView") || cls.contains("TablerIconView")) return;
        if (root instanceof android.widget.AdapterView || root instanceof android.widget.ScrollView || root instanceof android.widget.EditText) {
            if (root instanceof android.view.ViewGroup) {
                android.view.ViewGroup vg = (android.view.ViewGroup) root;
                for (int i = 0; i < vg.getChildCount(); i++) applyGlobalPressAnim(vg.getChildAt(i));
            }
            return;
        }
        if (root.isClickable() || root.hasOnClickListeners()) attachPressAnim(root);
        if (root instanceof android.view.ViewGroup) {
            android.view.ViewGroup vg = (android.view.ViewGroup) root;
            for (int i = 0; i < vg.getChildCount(); i++) applyGlobalPressAnim(vg.getChildAt(i));
        }
    }

    private static final java.util.Set<String> activeTasks = java.util.Collections.synchronizedSet(new java.util.HashSet<>());

    public static void runWithSpinner(Context ctx, final String taskKey, final Runnable bgTask, final Runnable uiDone) {
        runWithSpinnerOn(ctx, null, taskKey, bgTask, uiDone);
    }

    public static void runWithSpinnerOn(Context ctx, android.view.ViewGroup hostOverride, final String taskKey, final Runnable bgTask, final Runnable uiDone) {
        if (taskKey != null && !activeTasks.add(taskKey)) return;
        final android.app.Activity act = (ctx instanceof android.app.Activity) ? (android.app.Activity) ctx : null;
        final android.view.ViewGroup decor = hostOverride != null ? hostOverride : ((act != null && act.getWindow() != null) ? (android.view.ViewGroup) act.getWindow().getDecorView() : null);
        final View pb = spinner(ctx);
        final android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(dp(ctx, 168), dp(ctx, 168), android.view.Gravity.CENTER);
        final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        final boolean[] finished = {false};
        final Runnable showPb = () -> { if (!finished[0] && decor != null && pb.getParent() == null) decor.addView(pb, lp); };
        h.postDelayed(showPb, 220);
        new Thread(() -> {
            try { if (bgTask != null) bgTask.run(); } finally {
                if (taskKey != null) activeTasks.remove(taskKey);
                h.post(() -> {
                    finished[0] = true; h.removeCallbacks(showPb);
                    if (decor != null && pb.getParent() == decor) decor.removeView(pb);
                    if (uiDone != null) uiDone.run();
                });
            }
        }).start();
    }

    public interface OnFastScroll { void onJump(int targetIndex, int totalCount); }

    private static void svgArcTo(Path p, float x0, float y0, float rx, float ry, float phi, boolean largeArc, boolean sweep, float x, float y) {
        if (rx == 0 || ry == 0) { p.lineTo(x, y); return; }
        rx = Math.abs(rx); ry = Math.abs(ry);
        double rad = Math.toRadians(phi), cosP = Math.cos(rad), sinP = Math.sin(rad);
        double dx2 = (x0 - x) / 2.0, dy2 = (y0 - y) / 2.0;
        double x1 = cosP * dx2 + sinP * dy2, y1 = -sinP * dx2 + cosP * dy2;
        double x1_2 = x1 * x1, y1_2 = y1 * y1, rx_2 = rx * rx, ry_2 = ry * ry;
        double check = x1_2 / rx_2 + y1_2 / ry_2;
        if (check > 1.0) { double s = Math.sqrt(check); rx *= s; ry *= s; rx_2 = rx * rx; ry_2 = ry * ry; }
        double sign = (largeArc == sweep) ? -1.0 : 1.0;
        double sq = Math.max(0.0, (rx_2 * ry_2 - rx_2 * y1_2 - ry_2 * x1_2) / (rx_2 * y1_2 + ry_2 * x1_2));
        double coef = sign * Math.sqrt(sq);
        double cx1 = coef * ((rx * y1) / ry), cy1 = coef * (-(ry * x1) / rx);
        double cx = cosP * cx1 - sinP * cy1 + (x0 + x) / 2.0, cy = sinP * cx1 + cosP * cy1 + (y0 + y) / 2.0;
        double ux = (x1 - cx1) / rx, uy = (y1 - cy1) / ry, vx = (-x1 - cx1) / rx, vy = (-y1 - cy1) / ry;
        double n = Math.sqrt(ux * ux + uy * uy);
        double startA = Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, ux / n))));
        if (uy < 0) startA = -startA;
        double dA = Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, (ux * vx + uy * vy) / Math.sqrt((ux * ux + uy * uy) * (vx * vx + vy * vy))))));
        if (ux * vy - uy * vx < 0) dA = -dA;
        if (!sweep && dA > 0) dA -= 360.0;
        else if (sweep && dA < 0) dA += 360.0;
        p.arcTo(new RectF((float)(cx - rx), (float)(cy - ry), (float)(cx + rx), (float)(cy + ry)), (float)startA, (float)dA);
    }

    private static Bitmap bakeLucideHandBitmap(Context ctx, int szPx, boolean grabbed) {
        Bitmap bmp = Bitmap.createBitmap(szPx, szPx, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        float pad = szPx * 0.10f, sc = (szPx - pad * 2f) / 24f;
        c.save(); c.translate(pad + szPx * 0.08f, pad); c.scale(sc, sc);

        Path path = new Path();
        if (!grabbed) {
            path.moveTo(18, 11); path.lineTo(18, 6); svgArcTo(path, 18, 6, 2, 2, 0, false, false, 14, 6);
            path.lineTo(14, 4); svgArcTo(path, 14, 4, 2, 2, 0, false, false, 10, 4);
            path.lineTo(10, 6); svgArcTo(path, 10, 6, 2, 2, 0, false, false, 6, 6);
            path.lineTo(6, 14.5f); path.lineTo(5.24f, 13.24f);
            svgArcTo(path, 5.24f, 13.24f, 2, 2, 0, false, false, 2.41f, 16.06f);
            path.lineTo(6.01f, 19.66f); path.cubicTo(7.5f, 21.14f, 9.2f, 22, 12, 22);
            path.lineTo(14, 22); svgArcTo(path, 14, 22, 8, 8, 0, false, false, 22, 14);
            path.lineTo(22, 8); svgArcTo(path, 22, 8, 2, 2, 0, false, false, 18, 8);
            path.close();
        } else {
            path.moveTo(18, 11); path.lineTo(18, 9); svgArcTo(path, 18, 9, 2, 2, 0, false, false, 14, 9);
            path.lineTo(14, 8); svgArcTo(path, 14, 8, 2, 2, 0, false, false, 10, 8);
            path.lineTo(10, 9); svgArcTo(path, 10, 9, 2, 2, 0, false, false, 6, 9);
            path.lineTo(6, 13); svgArcTo(path, 6, 13, 2, 2, 0, false, false, 2, 14);
            svgArcTo(path, 2, 14, 8, 8, 0, false, false, 10, 22);
            path.lineTo(14, 22); svgArcTo(path, 14, 22, 8, 8, 0, false, false, 22, 14);
            path.lineTo(22, 11); svgArcTo(path, 22, 11, 2, 2, 0, false, false, 18, 11);
            path.close();
        }

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor((ThemeManager.get().accent & 0x00FFFFFF) | (grabbed ? 0x99000000 : 0x66000000));
        c.drawPath(path, fill);

        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setColor(0xEEFFFFFF);
        stroke.setStrokeWidth(1.8f);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        c.drawPath(path, stroke);

        if (!grabbed) {
            c.drawLine(14, 6, 14, 10, stroke);
            c.drawLine(10, 6, 10, 10.5f, stroke);
            c.drawLine(18, 8, 18, 11, stroke);
        } else {
            c.drawLine(14, 9, 14, 10.4f, stroke);
            c.drawLine(10, 9, 10, 10, stroke);
            c.drawLine(18, 11, 18, 11.5f, stroke);
            c.drawLine(6, 13, 6, 14.5f, stroke);
        }
        c.restore();
        return bmp;
    }

    public static void attachFastScrollHandle(final android.widget.AbsListView listView,
                                              final android.widget.FrameLayout container,
                                              final int topMargin, final int bottomMargin,
                                              final OnFastScroll onJump) {
        listView.setVerticalScrollBarEnabled(false);
        listView.setScrollBarSize(0);
        listView.setFastScrollEnabled(false);
        final Context ctx = container.getContext();
        final int sz = dp(ctx, 58);
        final Bitmap bmpNormal = bakeLucideHandBitmap(ctx, sz, false);
        final Bitmap bmpGrab = bakeLucideHandBitmap(ctx, sz, true);
        final android.widget.ImageView handle = new android.widget.ImageView(ctx);
        handle.setImageBitmap(bmpNormal);
        handle.setAlpha(0f);
        handle.setVisibility(View.GONE);
        android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(sz, sz, android.view.Gravity.TOP | android.view.Gravity.END);
        lp.rightMargin = 0;
        container.addView(handle, lp);

        final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());
        final boolean[] dragging = {false}, visible = {false};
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
            float topLim = topMargin, botLim = Math.max(topLim + 1f, container.getHeight() - bottomMargin - sz);
            if (ac == android.view.MotionEvent.ACTION_DOWN) {
                dragging[0] = true; handle.setImageBitmap(bmpGrab); showRun.run();
                handle.animate().scaleX(1.12f).scaleY(1.12f).setDuration(80).start();
                return true;
            } else if (ac == android.view.MotionEvent.ACTION_MOVE) {
                int[] loc = new int[2]; container.getLocationOnScreen(loc);
                float ny = Math.max(topLim, Math.min(botLim, ev.getRawY() - loc[1] - sz * 0.5f));
                handle.setTranslationY(ny);
                float ratio = (ny - topLim) / Math.max(1f, botLim - topLim);
                smoothRatio[0] = ratio;
                int target = Math.max(0, Math.min(tot - 1, Math.round(ratio * (tot - 1))));
                if (onJump != null) onJump.onJump(target, tot);
                return true;
            } else if (ac == android.view.MotionEvent.ACTION_UP || ac == android.view.MotionEvent.ACTION_CANCEL) {
                dragging[0] = false; handle.setImageBitmap(bmpNormal);
                handle.animate().scaleX(1f).scaleY(1f).setDuration(110).start();
                ui.removeCallbacks(hideRun); ui.postDelayed(hideRun, 1100);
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
                    float topLim = topMargin, botLim = Math.max(topLim + 1f, container.getHeight() - bottomMargin - sz);
                    float rawRatio = -1f;
                    if (fOff != null && fRng != null && fExt != null) {
                        try {
                            int off = (Integer) fOff.invoke(v), rng = (Integer) fRng.invoke(v), ext = (Integer) fExt.invoke(v);
                            rawRatio = Math.min(1f, Math.max(0f, (float) off / Math.max(1, rng - ext)));
                        } catch (Exception ignored) {}
                    }
                    if (rawRatio < 0f) rawRatio = Math.min(1f, Math.max(0f, (float) first / Math.max(1, tot - Math.max(1, vis))));
                    if (smoothRatio[0] < 0f) smoothRatio[0] = rawRatio;
                    else smoothRatio[0] += (rawRatio - smoothRatio[0]) * 0.35f;
                    handle.setTranslationY(topLim + smoothRatio[0] * (botLim - topLim));
                }
            }
        });
    }

    public static class PawPrintView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private int color = 0xFFDDDDDD;
        public PawPrintView(Context c) {
            super(c);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
        }
        public void setColor(int col) { color = col; invalidate(); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float s = Math.min(w, h) / 24f;
            c.save();
            c.translate((w - 24f * s) * 0.5f, (h - 24f * s) * 0.5f);
            p.setColor(color);
            p.setStrokeWidth(2.1f * s);
            c.drawCircle(11f * s, 4f * s, 2f * s, p);
            c.drawCircle(18f * s, 8f * s, 2f * s, p);
            c.drawCircle(20f * s, 16f * s, 2f * s, p);
            path.reset();
            path.moveTo(9f * s, 10f * s);
            path.arcTo(new RectF(4f * s, 10f * s, 14f * s, 20f * s), -90f, 90f);
            path.lineTo(14f * s, 18.5f * s);
            path.arcTo(new RectF(7f * s, 15f * s, 14f * s, 22f * s), 0f, 163f);
            path.quadTo(6.5f * s, 17.5f * s, 4.46f * s, 16.84f * s);
            path.arcTo(new RectF(2f * s, 10f * s, 9f * s, 17f * s), 107f, 163f);
            path.close();
            c.drawPath(path, p);
            c.restore();
        }
    }

    public static void attachFastScrollHandle(final android.widget.ScrollView scrollView,
                                              final android.widget.FrameLayout container,
                                              final int topMargin, final int bottomMargin) {
        scrollView.setVerticalScrollBarEnabled(false);
        final Context ctx = container.getContext();
        final int sz = dp(ctx, 58);
        final Bitmap bmpNormal = bakeLucideHandBitmap(ctx, sz, false);
        final Bitmap bmpGrab = bakeLucideHandBitmap(ctx, sz, true);
        final android.widget.ImageView handle = new android.widget.ImageView(ctx);
        handle.setImageBitmap(bmpNormal);
        handle.setAlpha(0f);
        handle.setVisibility(View.GONE);
        android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(sz, sz, android.view.Gravity.TOP | android.view.Gravity.END);
        lp.rightMargin = 0;
        container.addView(handle, lp);

        final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());
        final boolean[] dragging = {false}, visible = {false};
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
            if (scrollView.getVisibility() != View.VISIBLE || scrollView.getChildCount() == 0) return false;
            int maxScroll = Math.max(0, scrollView.getChildAt(0).getHeight() - scrollView.getHeight());
            if (maxScroll <= 10) return false;
            int ac = ev.getActionMasked();
            float topLim = topMargin, botLim = Math.max(topLim + 1f, container.getHeight() - bottomMargin - sz);
            if (ac == android.view.MotionEvent.ACTION_DOWN) {
                dragging[0] = true; handle.setImageBitmap(bmpGrab); showRun.run();
                handle.animate().scaleX(1.12f).scaleY(1.12f).setDuration(80).start();
                return true;
            } else if (ac == android.view.MotionEvent.ACTION_MOVE) {
                int[] loc = new int[2]; container.getLocationOnScreen(loc);
                float ny = Math.max(topLim, Math.min(botLim, ev.getRawY() - loc[1] - sz * 0.5f));
                handle.setTranslationY(ny);
                float ratio = (ny - topLim) / Math.max(1f, botLim - topLim);
                scrollView.scrollTo(0, Math.round(ratio * maxScroll));
                return true;
            } else if (ac == android.view.MotionEvent.ACTION_UP || ac == android.view.MotionEvent.ACTION_CANCEL) {
                dragging[0] = false; handle.setImageBitmap(bmpNormal);
                handle.animate().scaleX(1f).scaleY(1f).setDuration(110).start();
                ui.removeCallbacks(hideRun); ui.postDelayed(hideRun, 1100);
                return true;
            }
            return false;
        });

        scrollView.getViewTreeObserver().addOnScrollChangedListener(() -> {
            if (scrollView.getVisibility() != View.VISIBLE || scrollView.getChildCount() == 0 || container.getHeight() <= 0) return;
            int maxScroll = Math.max(0, scrollView.getChildAt(0).getHeight() - scrollView.getHeight());
            if (maxScroll <= 10) return;
            showRun.run();
            ui.removeCallbacks(hideRun); ui.postDelayed(hideRun, 1100);
            if (!dragging[0]) {
                float topLim = topMargin, botLim = Math.max(topLim + 1f, container.getHeight() - bottomMargin - sz);
                float ratio = Math.min(1f, Math.max(0f, (float) scrollView.getScrollY() / maxScroll));
                handle.setTranslationY(topLim + ratio * (botLim - topLim));
            }
        });
    }
}
