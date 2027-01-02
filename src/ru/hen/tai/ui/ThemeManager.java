package ru.hen.tai.ui;

import ru.hen.tai.data.*;
import ru.hen.tai.ui.*;
import ru.hen.tai.screens.*;


import android.content.*;
import android.graphics.*;
import android.graphics.drawable.BitmapDrawable;

public class ThemeManager {
    public static class Scheme {
        public final String id, name;
        public final int accent, accentBg, secondary, panelBg, cardTop, cardBot, stroke, patternTint;
        public Scheme(String id, String name, int accent, int accentBg, int secondary, int panelBg, int cardTop, int cardBot, int stroke, int patternTint) {
            this.id = id; this.name = name; this.accent = accent; this.accentBg = accentBg;
            this.secondary = secondary; this.panelBg = panelBg; this.cardTop = cardTop;
            this.cardBot = cardBot; this.stroke = stroke; this.patternTint = patternTint;
        }
    }

    public static final Scheme[] SCHEMES = {
        new Scheme("default", "Default (Purple)", 0xFF00BFFF, 0x2600BFFF, 0xFF03DAC6, 0xED121212, 0x4D242424, 0x4D141414, 0xFF444444, 0x949C92AC),
        new Scheme("dracula", "Dracula", 0xFFBD93F9, 0x26BD93F9, 0xFFFF79C6, 0xEE1E1F29, 0x4D282A36, 0x4D191A21, 0xFF44475A, 0x886272A4),
        new Scheme("catppuccin", "Catppuccin Mocha", 0xFFCBA6F7, 0x26CBA6F7, 0xFFF5C2E7, 0xEE181825, 0x4D1E1E2E, 0x4D11111B, 0xFF45475A, 0x887F849C),
        new Scheme("nord", "Nord", 0xFF88C0D0, 0x2688C0D0, 0xFF81A1C1, 0xEE242933, 0x4D2E3440, 0x4D1D212A, 0xFF4C566A, 0x885E81AC),
        new Scheme("gruvbox", "Gruvbox Dark", 0xFFFE8019, 0x26FE8019, 0xFFFABD2F, 0xEE1D2021, 0x4D282828, 0x4D141617, 0xFF504945, 0x88928374),
        new Scheme("tokyo", "Tokyo Night", 0xFF7AA2F7, 0x267AA2F7, 0xFFBB9AF7, 0xEE16161E, 0x4D1A1B26, 0x4D101016, 0xFF414868, 0x88565F89),
        new Scheme("onedark", "One Dark", 0xFF61AFEF, 0x2661AFEF, 0xFFC678DD, 0xEE1E2127, 0x4D282C34, 0x4D181A1F, 0xFF3E4451, 0x885C6370),
        new Scheme("solarized", "Solarized Dark", 0xFF2AA198, 0x262AA198, 0xFFB58900, 0xEE00212B, 0x4D073642, 0x4D001A22, 0xFF586E75, 0x88586E75),
        new Scheme("monokai", "Monokai Pro", 0xFFFFD866, 0x26FFD866, 0xFFFF6188, 0xEE19181A, 0x4D2D2A2E, 0x4D161517, 0xFF5B595C, 0x88727072),
        new Scheme("rosepine", "Rosé Pine", 0xFFEBBCBA, 0x26EBBCBA, 0xFFC4A7E7, 0xEE191724, 0x4D1F1D2E, 0x4D12101A, 0xFF403D52, 0x886E6A86)
    };

    private static Scheme current = SCHEMES[0];

    public static void init(Context c) {
        String id = c.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE).getString("nj_theme", "default");
        setById(c, id, false);
    }

    public static Scheme get() { return current; }

    public static void setById(Context c, String id, boolean save) {
        for (Scheme s : SCHEMES) if (s.id.equals(id)) { current = s; break; }
        if (save) c.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE).edit().putString("nj_theme", current.id).apply();
    }

    public static BitmapDrawable createPatternBg(Context c) {
        int sz = 40;
        Bitmap bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bmp);
        cv.drawColor(Color.BLACK);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(current.patternTint);
        p.setStyle(Paint.Style.FILL);
        drawPoly(cv, p, new float[]{0,38.59f,2.83f,35.76f,4.24f,37.17f,1.41f,40,0,40});
        drawPoly(cv, p, new float[]{0,1.4f,2.83f,4.23f,4.24f,2.82f,1.41f,0,0,0});
        drawPoly(cv, p, new float[]{38.59f,40,35.76f,37.17f,37.17f,35.76f,40,38.59f,40,40});
        drawPoly(cv, p, new float[]{40,1.41f,37.17f,4.24f,35.76f,2.83f,38.59f,0,40,0});
        drawPoly(cv, p, new float[]{20,18.6f,22.83f,15.77f,24.24f,17.18f,21.41f,20,24.24f,22.83f,22.83f,24.24f,20,21.41f,17.17f,24.24f,15.76f,22.83f,18.59f,20,15.76f,17.17f,17.17f,15.76f});
        BitmapDrawable bd = new BitmapDrawable(c.getResources(), bmp);
        bd.setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        return bd;
    }

    private static void drawPoly(Canvas c, Paint p, float[] pts) {
        Path path = new Path();
        path.moveTo(pts[0], pts[1]);
        for (int i = 2; i < pts.length; i += 2) path.lineTo(pts[i], pts[i + 1]);
        path.close();
        c.drawPath(path, p);
    }
}
