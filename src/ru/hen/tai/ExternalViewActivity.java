package ru.hen.tai;

import android.app.Activity;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import java.io.*;
import java.util.HashSet;
import ru.hen.tai.data.ComicRepo;
import ru.hen.tai.screens.AlbumScreen;
import ru.hen.tai.ui.*;

public class ExternalViewActivity extends Activity {
    private SwipeDeckView deck;
    private AlbumScreen albumScreen;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ThemeManager.init(this);
        UiKit.applyColorMode(this);
        if (Build.VERSION.SDK_INT >= 21) {
            Window w = getWindow();
            w.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS | WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION);
            w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            w.setStatusBarColor(Color.TRANSPARENT);
            w.setNavigationBarColor(Color.TRANSPARENT);
            w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
        if (Build.VERSION.SDK_INT >= 28) {
            try {
                WindowManager.LayoutParams lp = getWindow().getAttributes();
                lp.getClass().getField("layoutInDisplayCutoutMode").setInt(lp, 1);
                getWindow().setAttributes(lp);
            } catch (Exception ignored) {}
        }
        getWindow().setFormat(PixelFormat.TRANSLUCENT);
        getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));

        File f = resolveUriFile(getIntent() != null ? getIntent().getData() : null);
        if (f == null || !f.exists() || !f.isFile() || f.getParentFile() == null) {
            UiKit.toast(this, "Не удалось открыть файл");
            closeTask();
            return;
        }

        deck = new SwipeDeckView(this);
        deck.setBackgroundColor(Color.TRANSPARENT);
        deck.setSwipeCheck(() -> true);
        deck.setOnPopListener(() -> closeTask());
        setContentView(deck);

        File par = f.getParentFile();
        ComicRepo repo = new ComicRepo(this);
        albumScreen = new AlbumScreen(this, repo, deck, par.getAbsolutePath(), par.getName(), f.getName(), new HashSet<>(), null);
        albumScreen.openStandaloneReader();
    }

    public void closeTask() {
        if (albumScreen != null) { albumScreen.cleanup(); albumScreen = null; }
        if (Build.VERSION.SDK_INT >= 21) finishAndRemoveTask();
        else finish();
        overridePendingTransition(0, 0);
    }

    @Override
    public void onBackPressed() {
        closeTask();
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (albumScreen != null) albumScreen.onConfigChanged();
    }

    private File resolveUriFile(Uri uri) {
        if (uri == null) return null;
        if ("file".equalsIgnoreCase(uri.getScheme())) return new File(uri.getPath());
        try {
            Cursor c = getContentResolver().query(uri, new String[]{MediaStore.MediaColumns.DATA}, null, null, null);
            if (c != null) {
                try {
                    if (c.moveToFirst()) {
                        String p = c.getString(0);
                        if (p != null && new File(p).exists()) return new File(p);
                    }
                } finally { c.close(); }
            }
        } catch (Exception ignored) {}
        try {
            String path = uri.getPath();
            if (path != null) {
                int idx = path.indexOf("/storage/");
                if (idx != -1) {
                    File f = new File(path.substring(idx));
                    if (f.exists()) return f;
                }
            }
            String name = uri.getLastPathSegment();
            if (name != null && name.contains("/")) name = name.substring(name.lastIndexOf('/') + 1);
            if (name == null || !name.contains(".")) name = "ext_" + System.currentTimeMillis() + ".jpg";
            File tmp = new File(getCacheDir(), "ext_view");
            if (!tmp.exists()) tmp.mkdirs();
            File out = new File(tmp, name);
            try (InputStream is = getContentResolver().openInputStream(uri); OutputStream os = new FileOutputStream(out)) {
                if (is != null) {
                    byte[] buf = new byte[8192]; int r;
                    while ((r = is.read(buf)) != -1) os.write(buf, 0, r);
                    return out;
                }
            }
        } catch (Exception ignored) {}
        return null;
    }
}
