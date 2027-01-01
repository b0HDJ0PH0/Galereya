package ru.hen.tai.data;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import org.json.*;
import java.io.File;
import java.util.*;

public class DbStore {
    public static class FavPic {
        public final String rootPath, relPath, absPath, entryName, fileName;
        public final long mtime;
        public FavPic(String root, String rel, long mt) {
            rootPath = root; relPath = rel; mtime = mt;
            int sep = rel.indexOf("::");
            if (sep != -1) {
                absPath = root + "/" + rel.substring(0, sep);
                entryName = rel.substring(sep + 2);
                int sl = entryName.lastIndexOf('/');
                fileName = sl != -1 ? entryName.substring(sl + 1) : entryName;
            } else {
                absPath = root + "/" + rel;
                entryName = null;
                int sl = rel.lastIndexOf('/');
                fileName = sl != -1 ? rel.substring(sl + 1) : rel;
            }
        }
        public String uniqueKey() { return rootPath + "/" + relPath; }
    }

    private final Context ctx;
    public DbStore(Context c) { this.ctx = c.getApplicationContext(); }

    public List<String> getConfiguredRoots() {
        List<String> out = new ArrayList<>();
        try {
            String raw = ctx.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE).getString("paths_json", "");
            if (raw.isEmpty()) { out.add("/storage/emulated/0/Download"); return out; }
            JSONArray a = new JSONArray(raw);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                if (o.optBoolean("enabled", true)) {
                    String p = o.optString("path", "").trim();
                    if (!p.isEmpty()) out.add(p.endsWith("/") ? p.substring(0, p.length() - 1) : p);
                }
            }
        } catch (Exception ignored) {}
        return out;
    }

    private String[] splitRoot(String absPath) {
        if (absPath == null) return null;
        String bestRoot = null;
        for (String r : getConfiguredRoots()) {
            if (absPath.equals(r) || absPath.startsWith(r + "/")) {
                if (bestRoot == null || r.length() > bestRoot.length()) bestRoot = r;
            }
        }
        if (bestRoot == null) return null;
        String rel = absPath.equals(bestRoot) ? "" : absPath.substring(bestRoot.length() + 1);
        return new String[]{bestRoot, rel};
    }

    private SQLiteDatabase openDb(String root, boolean createIfMissing) {
        File dir = new File(root);
        if (!dir.exists() || !dir.isDirectory()) return null;
        File dbFile = new File(dir, ".galereya.db");
        if (!createIfMissing && !dbFile.exists()) return null;
        try {
            SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(dbFile, null);
            db.execSQL("CREATE TABLE IF NOT EXISTS items (rel_path TEXT PRIMARY KEY, is_fav INTEGER DEFAULT 0, is_todo INTEGER DEFAULT 0, updated_at INTEGER DEFAULT 0)");
            db.execSQL("CREATE TABLE IF NOT EXISTS fav_pics (rel_path TEXT PRIMARY KEY, mtime INTEGER DEFAULT 0, added_at INTEGER DEFAULT 0)"); try { db.execSQL("ALTER TABLE fav_pics ADD COLUMN added_at INTEGER DEFAULT 0"); } catch (Exception ignored) {}
            return db;
        } catch (Exception e) { return null; }
    }

    public void syncFromDbs(Set<String> favOut, Set<String> todoOut) { syncFromDbs(favOut, todoOut, null); }
    public void syncFromDbs(Set<String> favOut, Set<String> todoOut, Map<String, Long> favTimesOut) {
        for (String root : getConfiguredRoots()) {
            SQLiteDatabase db = openDb(root, false);
            if (db == null) continue;
            try (Cursor c = db.rawQuery("SELECT rel_path, is_fav, is_todo, updated_at FROM items", null)) {
                while (c.moveToNext()) {
                    String rel = c.getString(0);
                    String full = rel.isEmpty() ? root : (root + "/" + rel);
                    if (c.getInt(1) == 1) { favOut.add(full); if (favTimesOut != null) favTimesOut.put(full, c.getLong(3)); }
                    if (c.getInt(2) == 1) todoOut.add(full);
                }
            } catch (Exception ignored) {}
            db.close();
        }
    }

    public void setItemFlags(String absPath, boolean fav, boolean todo) {
        String[] sr = splitRoot(absPath);
        if (sr == null || sr[1].isEmpty()) return;
        SQLiteDatabase db = openDb(sr[0], fav || todo);
        if (db == null) return;
        try {
            if (!fav && !todo) db.delete("items", "rel_path=?", new String[]{sr[1]});
            else {
                ContentValues cv = new ContentValues();
                cv.put("rel_path", sr[1]); cv.put("is_fav", fav ? 1 : 0); cv.put("is_todo", todo ? 1 : 0);
                cv.put("updated_at", System.currentTimeMillis());
                db.insertWithOnConflict("items", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
            }
        } catch (Exception ignored) {}
        db.close();
    }

    public boolean isPicFav(String absFileOrCbz, String entryName) {
        String[] sr = splitRoot(absFileOrCbz);
        if (sr == null || sr[1].isEmpty()) return false;
        String rel = entryName != null ? (sr[1] + "::" + entryName) : sr[1];
        SQLiteDatabase db = openDb(sr[0], false);
        if (db == null) return false;
        boolean res = false;
        try (Cursor c = db.rawQuery("SELECT 1 FROM fav_pics WHERE rel_path=?", new String[]{rel})) {
            res = c.moveToFirst();
        } catch (Exception ignored) {}
        db.close();
        return res;
    }

    public Set<String> getAlbumFavPics(String albumAbsPath) {
        Set<String> set = new HashSet<>();
        String[] sr = splitRoot(albumAbsPath);
        if (sr == null || sr[1].isEmpty()) return set;
        SQLiteDatabase db = openDb(sr[0], false);
        if (db == null) return set;
        String p1 = sr[1] + "/%", p2 = sr[1] + "::%";
        try (Cursor c = db.rawQuery("SELECT rel_path FROM fav_pics WHERE rel_path LIKE ? OR rel_path LIKE ?", new String[]{p1, p2})) {
            while (c.moveToNext()) set.add(sr[0] + "/" + c.getString(0));
        } catch (Exception ignored) {}
        db.close();
        return set;
    }

    public void setPicFav(String absFileOrCbz, String entryName, boolean fav, long mtime) {
        String[] sr = splitRoot(absFileOrCbz);
        if (sr == null || sr[1].isEmpty()) return;
        String rel = entryName != null ? (sr[1] + "::" + entryName) : sr[1];
        SQLiteDatabase db = openDb(sr[0], fav);
        if (db == null) return;
        try {
            if (!fav) db.delete("fav_pics", "rel_path=?", new String[]{rel});
            else {
                ContentValues cv = new ContentValues();
                cv.put("rel_path", rel); cv.put("mtime", mtime); cv.put("added_at", System.currentTimeMillis());
                db.insertWithOnConflict("fav_pics", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
            }
        } catch (Exception ignored) {}
        db.close();
    }

    public List<FavPic> getAllFavPics() {
        List<FavPic> res = new ArrayList<>();
        for (String root : getConfiguredRoots()) {
            SQLiteDatabase db = openDb(root, false);
            if (db == null) continue;
            try (Cursor c = db.rawQuery("SELECT rel_path, mtime, added_at FROM fav_pics", null)) {
                while (c.moveToNext()) { long at = c.getLong(2); res.add(new FavPic(root, c.getString(0), at > 0 ? at : c.getLong(1))); }
            } catch (Exception ignored) {}
            db.close();
        }
        return res;
    }

    public void onRename(String oldAbs, String newAbs) {
        String[] s1 = splitRoot(oldAbs), s2 = splitRoot(newAbs);
        if (s1 == null || s2 == null || !s1[0].equals(s2[0])) return;
        SQLiteDatabase db = openDb(s1[0], false);
        if (db == null) return;
        try {
            db.execSQL("UPDATE OR REPLACE items SET rel_path = ? || substr(rel_path, ?) WHERE rel_path = ? OR rel_path LIKE ?",
                new Object[]{s2[1], s1[1].length() + 1, s1[1], s1[1] + "/%"});
            db.execSQL("UPDATE OR REPLACE fav_pics SET rel_path = ? || substr(rel_path, ?) WHERE rel_path = ? OR rel_path LIKE ? OR rel_path LIKE ?",
                new Object[]{s2[1], s1[1].length() + 1, s1[1], s1[1] + "/%", s1[1] + "::%"});
        } catch (Exception ignored) {}
        db.close();
    }

    public void onDelete(String absPath) {
        String[] sr = splitRoot(absPath);
        if (sr == null || sr[1].isEmpty()) return;
        SQLiteDatabase db = openDb(sr[0], false);
        if (db == null) return;
        try {
            db.delete("items", "rel_path=? OR rel_path LIKE ?", new String[]{sr[1], sr[1] + "/%"});
            db.delete("fav_pics", "rel_path=? OR rel_path LIKE ? OR rel_path LIKE ?", new String[]{sr[1], sr[1] + "/%", sr[1] + "::%"});
        } catch (Exception ignored) {}
        db.close();
    }
}
