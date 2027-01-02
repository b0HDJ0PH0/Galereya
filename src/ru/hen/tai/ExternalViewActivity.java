package ru.hen.tai;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import java.io.*;
import ru.hen.tai.screens.ExternalViewerScreen;
import ru.hen.tai.ui.*;

public class ExternalViewActivity extends Activity {
    private ExternalViewerScreen viewer;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ThemeManager.init(this);
        UiKit.applyColorMode(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        getWindow().setFormat(android.graphics.PixelFormat.TRANSLUCENT);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));

        File f = resolveUriFile(getIntent() != null ? getIntent().getData() : null);
        if (f == null || !f.exists() || !f.isFile()) {
            UiKit.toast(this, "Не удалось открыть файл");
            closeTask();
            return;
        }
        viewer = new ExternalViewerScreen(this, f);
        setContentView(viewer.getView());
        viewer.start();
    }

    public void closeTask() {
        if (viewer != null) { viewer.cleanup(); viewer = null; }
        if (Build.VERSION.SDK_INT >= 21) finishAndRemoveTask();
        else finish();
        overridePendingTransition(0, 0);
    }

    @Override
    public void onBackPressed() {
        if (viewer != null) viewer.closeViewer();
        else closeTask();
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (viewer != null) viewer.onConfigChanged();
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
