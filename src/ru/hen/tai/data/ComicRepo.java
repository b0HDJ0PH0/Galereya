package ru.hen.tai.data;

import ru.hen.tai.data.*;
import ru.hen.tai.ui.*;
import ru.hen.tai.screens.*;

import android.content.*;
import android.graphics.*;
import android.text.TextUtils;
import org.json.*;
import org.xmlpull.v1.*;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;

public class ComicRepo {
    public static final String[] IMG_EXTS = {".jpg",".jpeg",".png",".webp",".gif",".bmp",".avif"};
    private final Context ctx;
    private final SharedPreferences prefs;
    public interface ScanListener { void onProgress(int count); void onComplete(List<ComicItem> items); }

    public ComicRepo(Context ctx) {
        this.ctx = ctx.getApplicationContext();
        this.prefs = this.ctx.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE);
    }
    public static boolean isImg(String n) {
        String l = n.toLowerCase();
        for (String e : IMG_EXTS) if (l.endsWith(e)) return true;
        return false;
    }
    public static String stripCbz(String n) {
        return n.toLowerCase().endsWith(".cbz") ? n.substring(0, n.length() - 4) : n;
    }
    public Set<String> getStringSetPref(String key) {
        Set<String> set = new HashSet<>();
        try { JSONArray a = new JSONArray(prefs.getString(key, "[]")); for (int i = 0; i < a.length(); i++) set.add(a.getString(i)); } catch (Exception ignored) {}
        return set;
    }
    public void saveStringSetPref(String key, Set<String> set) {
        JSONArray a = new JSONArray(); for (String s : set) a.put(s);
        prefs.edit().putString(key, a.toString()).apply();
    }
    public JSONObject getCustomCovers() {
        try { return new JSONObject(prefs.getString("custom_covers", "{}")); } catch (Exception e) { return new JSONObject(); }
    }
    public void setCustomCover(String albumPath, String uri) {
        try {
            JSONObject jo = getCustomCovers(); jo.put(albumPath, uri);
            prefs.edit().putString("custom_covers", jo.toString()).apply();
            List<ComicItem> list = loadCache();
            for (ComicItem it : list) if (albumPath.equals(it.path)) { it.cover = uri; it.orig = uri; }
            saveCache(list);
        } catch (Exception ignored) {}
    }
    public String getPathsJson() {
        String raw = prefs.getString("paths_json", "");
        if (!raw.isEmpty()) return raw;
        try { JSONArray a = new JSONArray(); JSONObject o = new JSONObject(); o.put("path", "/storage/emulated/0/Download"); o.put("enabled", true); a.put(o); return a.toString(); } catch (Exception e) { return "[]"; }
    }
    public void savePathsJson(String json) { prefs.edit().putString("paths_json", json).apply(); }
    public String getCacheStats() {
        long b = dirSize(new File(ctx.getCacheDir(), "thumbs2")) + dirSize(new File(ctx.getCacheDir(), "avif_t"));
        return String.format(Locale.US, "%.1f МБ", b / (1024.0 * 1024.0));
    }
    public void clearAppCache() {
        cleanDir(new File(ctx.getCacheDir(), "thumbs2")); cleanDir(new File(ctx.getCacheDir(), "avif_t")); cleanDir(new File(ctx.getCacheDir(), "avif_tmp"));
    }
    public static void cleanDir(File d) { if (d != null && d.exists()) { File[] fs = d.listFiles(); if (fs != null) for (File f : fs) f.delete(); } }
    private long dirSize(File d) {
        if (d == null || !d.exists()) return 0;
        long s = 0; File[] fs = d.listFiles();
        if (fs != null) for (File f : fs) s += f.isDirectory() ? dirSize(f) : f.length();
        return s;
    }
    public List<ComicItem> loadCache() {
        List<ComicItem> res = new ArrayList<>();
        try {
            File f = new File(ctx.getFilesDir(), "cache.json"); if (!f.exists()) return res;
            FileInputStream fis = new FileInputStream(f); byte[] d = new byte[(int) f.length()]; fis.read(d); fis.close();
            JSONArray arr = new JSONArray(new String(d, "UTF-8")); JSONObject cc = getCustomCovers();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i); ComicItem it = new ComicItem();
                it.folder = o.optString("folder", ""); it.path = o.optString("path", ""); it.parentPath = o.optString("parentPath", "");
                it.isRootChild = o.optBoolean("isRootChild", false); it.isGroup = o.optBoolean("isGroup", false); it.isCbz = o.optBoolean("isCbz", false);
                it.cover = o.optString("cover", ""); it.orig = o.optString("orig", "");
                if (cc.has(it.path)) { it.cover = cc.optString(it.path, it.cover); it.orig = it.cover; }
                it.mtime = o.optLong("mtime", 0); it.fileMtime = o.optLong("fileMtime", it.mtime);
                JSONArray ta = o.optJSONArray("tags"); if (ta != null) for (int j = 0; j < ta.length(); j++) it.tags.add(ta.getString(j));
                res.add(it);
            }
        } catch (Exception ignored) {}
        return res;
    }
    public void saveCache(List<ComicItem> items) {
        try {
            JSONArray arr = new JSONArray();
            for (ComicItem it : items) {
                JSONObject o = new JSONObject(); o.put("folder", it.folder); o.put("path", it.path); o.put("parentPath", it.parentPath);
                o.put("isRootChild", it.isRootChild); o.put("isGroup", it.isGroup); o.put("isCbz", it.isCbz);
                o.put("cover", it.cover); o.put("orig", it.orig); o.put("mtime", it.mtime); o.put("fileMtime", it.fileMtime);
                o.put("tags", new JSONArray(it.tags)); arr.put(o);
            }
            FileOutputStream fos = new FileOutputStream(new File(ctx.getFilesDir(), "cache.json"));
            fos.write(arr.toString().getBytes("UTF-8")); fos.close();
        } catch (Exception ignored) {}
    }
    public void scanAsync(final ScanListener l) {
        new Thread(() -> {
            File thumbsDir = new File(ctx.getCacheDir(), "thumbs2"); if (!thumbsDir.exists()) thumbsDir.mkdirs();
            List<ComicItem> list = new ArrayList<>(); Set<String> seen = new HashSet<>();
            try {
                JSONArray paths = new JSONArray(getPathsJson());
                for (int i = 0; i < paths.length(); i++) {
                    JSONObject p = paths.getJSONObject(i);
                    if (p.optBoolean("enabled", true)) {
                        File rootDir = new File(p.optString("path", "").trim());
                        if (rootDir.exists() && rootDir.isDirectory()) walk(rootDir, rootDir, thumbsDir, list, seen, l);
                    }
                }
            } catch (Exception ignored) {}
            saveCache(list); if (l != null) l.onComplete(list);
        }).start();
    }
    private boolean walk(File dir, File rootDir, File thumbsDir, List<ComicItem> list, Set<String> seen, ScanListener l) {
        File[] files = dir.listFiles(); if (files == null) return false;
        Arrays.sort(files, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        File origXml = null, customXml = null; List<File> subDirs = new ArrayList<>(), cbzFiles = new ArrayList<>(); int imgCount = 0;
        for (File f : files) {
            if (f.isDirectory()) subDirs.add(f);
            else {
                String low = f.getName().toLowerCase();
                if (isImg(low)) imgCount++;
                else if (low.endsWith(".cbz")) cbzFiles.add(f);
                else if (low.equals("comickinfo_custom.xml") || low.equals("comicinfo_custom.xml")) customXml = f;
                else if (low.endsWith(".xml") && (low.contains("comic") || low.contains("info"))) origXml = f;
            }
        }
        if (imgCount < 2 && customXml != null) { try { customXml.delete(); } catch (Exception ignored) {} customXml = null; }
        boolean hasChild = false;
        for (File s : subDirs) if (walk(s, rootDir, thumbsDir, list, seen, l)) hasChild = true;
        for (File cbz : cbzFiles) if (processCbz(cbz, rootDir, thumbsDir, list, seen, l)) hasChild = true;
        File xmlFile = (origXml != null) ? origXml : customXml;
        boolean isAlbum = (xmlFile != null || (!dir.equals(rootDir) && imgCount >= 2));
        boolean isGroup = (!dir.equals(rootDir) && !isAlbum && hasChild);
        if ((isAlbum || isGroup) && !seen.contains(dir.getAbsolutePath())) {
            seen.add(dir.getAbsolutePath());
            try {
                ComicItem it = new ComicItem(); it.folder = dir.getName(); it.path = dir.getAbsolutePath();
                it.parentPath = dir.getParentFile() != null ? dir.getParentFile().getAbsolutePath() : "";
                it.isRootChild = dir.getParentFile() != null && dir.getParentFile().equals(rootDir);
                it.isGroup = isGroup; it.isCbz = false;
                String[] uris = resolveCoverUris(dir, rootDir, thumbsDir); it.cover = uris[0]; it.orig = uris[1];
                it.mtime = dir.lastModified(); it.fileMtime = getFirstFileMtime(dir);
                if (xmlFile != null) it.tags = parseTags(new FileInputStream(xmlFile));
                list.add(it); if (l != null && list.size() % 15 == 0) l.onProgress(list.size());
            } catch (Exception ignored) {}
        }
        return isAlbum || hasChild;
    }
    private boolean processCbz(File cbz, File rootDir, File thumbsDir, List<ComicItem> list, Set<String> seen, ScanListener l) {
        if (seen.contains(cbz.getAbsolutePath())) return true;
        ZipFile zf = null;
        try {
            zf = new ZipFile(cbz); List<String> imgs = new ArrayList<>(); ZipEntry xmlEntry = null;
            Enumeration<? extends ZipEntry> en = zf.entries();
            while (en.hasMoreElements()) {
                ZipEntry ze = en.nextElement(); if (ze.isDirectory()) continue;
                String n = ze.getName(), low = n.toLowerCase();
                if (isImg(low)) imgs.add(n); else if (low.endsWith(".xml") && (low.contains("comic") || low.contains("info"))) xmlEntry = ze;
            }
            if (imgs.isEmpty() && xmlEntry == null) return false;
            Collections.sort(imgs, String::compareToIgnoreCase);
            String coverEntry = null;
            for (String im : imgs) {
                String base = im.contains("/") ? im.substring(im.lastIndexOf('/') + 1).toLowerCase() : im.toLowerCase();
                if (base.startsWith("cover.")) { coverEntry = im; break; }
            }
            if (coverEntry == null && !imgs.isEmpty()) coverEntry = imgs.get(0);
            ComicItem it = new ComicItem(); it.folder = stripCbz(cbz.getName()); it.path = cbz.getAbsolutePath();
            it.parentPath = cbz.getParentFile() != null ? cbz.getParentFile().getAbsolutePath() : "";
            it.isRootChild = cbz.getParentFile() != null && cbz.getParentFile().equals(rootDir);
            it.isGroup = false; it.isCbz = true;
            if (coverEntry != null) {
                String fb = "cbz://" + cbz.getAbsolutePath() + "::" + coverEntry;
                File tf = getOrCreateCbzThumb(cbz, zf, coverEntry, thumbsDir);
                it.cover = tf != null ? ("file://" + tf.getAbsolutePath()) : fb;
                it.orig = fb;
            }
            it.mtime = cbz.lastModified(); it.fileMtime = cbz.lastModified();
            if (xmlEntry != null) it.tags = parseTags(zf.getInputStream(xmlEntry));
            else { File sx = new File(cbz.getParentFile(), it.folder + ".xml"); if (sx.exists()) it.tags = parseTags(new FileInputStream(sx)); }
            seen.add(cbz.getAbsolutePath()); list.add(it); if (l != null && list.size() % 15 == 0) l.onProgress(list.size());
            return true;
        } catch (Exception e) { return false; } finally { if (zf != null) try { zf.close(); } catch (Exception ignored) {} }
    }
    private long getFirstFileMtime(File dir) {
        File[] fs = dir.listFiles(); if (fs == null) return dir.lastModified();
        Arrays.sort(fs, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        for (File f : fs) if (f.isFile() && isImg(f.getName())) return f.lastModified();
        for (File f : fs) if (f.isDirectory()) { long t = getFirstFileMtime(f); if (t > 0) return t; }
        return dir.lastModified();
    }
    private String[] resolveCoverUris(File dir, File rootDir, File thumbsDir) {
        File cover = findCover(dir, rootDir);
        if (cover != null) { String u = "file://" + cover.getAbsolutePath(); File tf = getOrCreateThumb(cover, thumbsDir); return new String[]{tf != null ? "file://" + tf.getAbsolutePath() : u, u}; }
        File cbz = findFirstCbz(dir);
        if (cbz != null) {
            ZipFile zf = null;
            try {
                zf = new ZipFile(cbz); List<String> imgs = new ArrayList<>(); Enumeration<? extends ZipEntry> en = zf.entries();
                while (en.hasMoreElements()) { ZipEntry ze = en.nextElement(); if (!ze.isDirectory() && isImg(ze.getName())) imgs.add(ze.getName()); }
                Collections.sort(imgs, String::compareToIgnoreCase);
                if (!imgs.isEmpty()) { File tf = getOrCreateCbzThumb(cbz, zf, imgs.get(0), thumbsDir); if (tf != null) { String u = "file://" + tf.getAbsolutePath(); return new String[]{u, u}; } }
            } catch (Exception ignored) {} finally { if (zf != null) try { zf.close(); } catch (Exception ignored) {} }
        }
        return new String[]{"", ""};
    }
    private File findFirstCbz(File dir) {
        File[] fs = dir.listFiles(); if (fs == null) return null;
        Arrays.sort(fs, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        for (File f : fs) if (f.isFile() && f.getName().toLowerCase().endsWith(".cbz")) return f;
        for (File f : fs) if (f.isDirectory()) { File r = findFirstCbz(f); if (r != null) return r; }
        return null;
    }
    private File findCover(File dir, File rootDir) {
        File[] files = dir.listFiles();
        if (files != null) {
            Arrays.sort(files, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
            File first = null;
            for (File f : files) if (f.isFile() && isImg(f.getName())) { if (first == null) first = f; if (f.getName().toLowerCase().startsWith("cover.")) return f; }
            if (first != null) return first;
            for (File f : files) if (f.isDirectory()) { File sc = findFirstImg(f); if (sc != null) return sc; }
        }
        File parent = dir.getParentFile();
        if (parent != null && !parent.equals(rootDir)) {
            File[] pf = parent.listFiles();
            if (pf != null) for (File f : pf) if (f.isFile() && isImg(f.getName()) && f.getName().toLowerCase().startsWith("cover.")) return f;
        }
        return null;
    }
    private File findFirstImg(File dir) {
        File[] fs = dir.listFiles(); if (fs == null) return null;
        Arrays.sort(fs, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        for (File f : fs) if (f.isFile() && isImg(f.getName())) return f;
        for (File f : fs) if (f.isDirectory()) { File r = findFirstImg(f); if (r != null) return r; }
        return null;
    }
    private File getOrCreateThumb(File orig, File thumbsDir) {
        try {
            File out = new File(thumbsDir, md5(orig.getAbsolutePath()) + ".jpg"); if (out.exists() && out.length() > 0) return out;
            BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true; BitmapFactory.decodeFile(orig.getAbsolutePath(), o);
            if (o.outWidth <= 0 || o.outHeight <= 0) return null;
            int s = 1; while ((o.outHeight / 2 / s) >= 240 && (o.outWidth / 2 / s) >= 160) s *= 2;
            o.inJustDecodeBounds = false; o.inSampleSize = s; Bitmap bmp = BitmapFactory.decodeFile(orig.getAbsolutePath(), o); if (bmp == null) return null;
            FileOutputStream fos = new FileOutputStream(out); bmp.compress(Bitmap.CompressFormat.JPEG, 72, fos); fos.close(); bmp.recycle(); return out;
        } catch (Exception e) { return null; }
    }
    private File getOrCreateCbzThumb(File cbz, ZipFile zf, String entryName, File thumbsDir) {
        try {
            File out = new File(thumbsDir, md5(cbz.getAbsolutePath() + "::" + entryName) + ".jpg"); if (out.exists() && out.length() > 0) return out;
            ZipEntry ze = zf.getEntry(entryName);
            if (ze == null) return null;
            if (entryName.toLowerCase().endsWith(".avif") && AvifNative.isAvailable()) {
                try (InputStream ia = zf.getInputStream(ze)) {
                    Bitmap ab = AvifNative.decodeStream(ia, 480);
                    if (ab != null) { FileOutputStream fos = new FileOutputStream(out); ab.compress(Bitmap.CompressFormat.JPEG, 76, fos); fos.close(); ab.recycle(); return out; }
                }
            }
            BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true; InputStream is1 = zf.getInputStream(ze); BitmapFactory.decodeStream(is1, null, o); is1.close();
            if (o.outWidth <= 0 || o.outHeight <= 0) return null;
            int s = 1; while ((o.outHeight / 2 / s) >= 240 && (o.outWidth / 2 / s) >= 160) s *= 2;
            o.inJustDecodeBounds = false; o.inSampleSize = s; InputStream is2 = zf.getInputStream(ze); Bitmap bmp = BitmapFactory.decodeStream(is2, null, o); is2.close(); if (bmp == null) return null;
            FileOutputStream fos = new FileOutputStream(out); bmp.compress(Bitmap.CompressFormat.JPEG, 72, fos); fos.close(); bmp.recycle(); return out;
        } catch (Exception e) { return null; }
    }
    private String md5(String s) throws Exception {
        byte[] d = MessageDigest.getInstance("MD5").digest(s.getBytes("UTF-8"));
        StringBuilder sb = new StringBuilder(); for (byte b : d) sb.append(String.format("%02x", b)); return sb.toString();
    }
    public List<String> parseTags(InputStream is) throws Exception {
        List<String> tags = new ArrayList<>(); XmlPullParser p = XmlPullParserFactory.newInstance().newPullParser(); p.setInput(is, "UTF-8");
        int ev = p.getEventType(); String curType = null;
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG) {
                String tn = p.getName();
                if ("Genre".equalsIgnoreCase(tn)) curType = "g:"; else if ("Penciller".equalsIgnoreCase(tn)) curType = "p:"; else if ("Writer".equalsIgnoreCase(tn)) curType = "w:";
            } else if (ev == XmlPullParser.TEXT && curType != null) {
                String txt = p.getText(); if (txt != null) for (String part : txt.split(",")) { String t = part.trim(); if (!t.isEmpty()) tags.add(curType + t); }
            } else if (ev == XmlPullParser.END_TAG) {
                String tn = p.getName(); if ("Genre".equalsIgnoreCase(tn) || "Penciller".equalsIgnoreCase(tn) || "Writer".equalsIgnoreCase(tn)) curType = null;
            }
            ev = p.next();
        }
        is.close(); return tags;
    }
    private String escXml(String s) { return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }
    public void writeTagsXmlFile(File xmlFile, String title, List<String> tags) throws Exception {
        List<String> g = new ArrayList<>(), w = new ArrayList<>(), p = new ArrayList<>();
        for (String t : tags) { if (t.startsWith("g:")) g.add(t.substring(2)); else if (t.startsWith("w:")) w.add(t.substring(2)); else if (t.startsWith("p:")) p.add(t.substring(2)); }
        StringBuilder sb = new StringBuilder("<?xml version='1.0' encoding='UTF-8' ?>\n<ComicInfo>\n  <Title>").append(escXml(title)).append("</Title>\n");
        if (!g.isEmpty()) sb.append("  <Genre>").append(escXml(TextUtils.join(", ", g))).append("</Genre>\n");
        if (!w.isEmpty()) sb.append("  <Writer>").append(escXml(TextUtils.join(", ", w))).append("</Writer>\n");
        if (!p.isEmpty()) sb.append("  <Penciller>").append(escXml(TextUtils.join(", ", p))).append("</Penciller>\n");
        sb.append("</ComicInfo>\n");
        FileOutputStream fos = new FileOutputStream(xmlFile); fos.write(sb.toString().getBytes("UTF-8")); fos.close();
    }
    public String buildTagsXmlString(String title, List<String> tags) {
        List<String> g = new ArrayList<>(), w = new ArrayList<>(), p = new ArrayList<>();
        for (String t : tags) {
            if (t.startsWith("g:")) g.add(t.substring(2));
            else if (t.startsWith("w:")) w.add(t.substring(2));
            else if (t.startsWith("p:")) p.add(t.substring(2));
        }
        StringBuilder sb = new StringBuilder("<?xml version='1.0' encoding='UTF-8' ?>\n<ComicInfo>\n <Title>").append(escXml(title)).append("</Title>\n");
        if (!g.isEmpty()) sb.append(" <Genre>").append(escXml(TextUtils.join(", ", g))).append("</Genre>\n");
        if (!w.isEmpty()) sb.append(" <Writer>").append(escXml(TextUtils.join(", ", w))).append("</Writer>\n");
        if (!p.isEmpty()) sb.append(" <Penciller>").append(escXml(TextUtils.join(", ", p))).append("</Penciller>\n");
        sb.append("</ComicInfo>\n");
        return sb.toString();
    }

    public boolean deleteCbzEntry(File cbzFile, String targetEntry) {
        File tmp = new File(cbzFile.getParentFile(), cbzFile.getName() + ".tmp_del");
        try {
            ZipFile zf = new ZipFile(cbzFile);
            ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(tmp));
            Enumeration<? extends ZipEntry> en = zf.entries();
            byte[] buf = new byte[16384];
            while (en.hasMoreElements()) {
                ZipEntry ze = en.nextElement();
                if (!ze.isDirectory() && ze.getName().equals(targetEntry)) continue;
                ZipEntry outZe = new ZipEntry(ze.getName()); outZe.setTime(ze.getTime());
                if (ze.getMethod() == ZipEntry.STORED && ze.getSize() >= 0 && ze.getCrc() >= 0) {
                    outZe.setMethod(ZipEntry.STORED); outZe.setSize(ze.getSize());
                    outZe.setCompressedSize(ze.getCompressedSize()); outZe.setCrc(ze.getCrc());
                }
                zos.putNextEntry(outZe);
                if (!ze.isDirectory()) { InputStream is = zf.getInputStream(ze); int r; while ((r = is.read(buf)) != -1) zos.write(buf, 0, r); is.close(); }
                zos.closeEntry();
            }
            zos.close(); zf.close();
            if (cbzFile.delete() && tmp.renameTo(cbzFile)) return true;
        } catch (Exception ignored) {}
        if (tmp.exists()) tmp.delete();
        return false;
    }
    public boolean replaceCbzEntry(File cbzFile, String targetEntry, byte[] newBytes) {
        File tmp = new File(cbzFile.getParentFile(), cbzFile.getName() + ".tmp_rot");
        try {
            ZipFile zf = new ZipFile(cbzFile);
            ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(tmp));
            Enumeration<? extends ZipEntry> en = zf.entries();
            byte[] buf = new byte[16384];
            while (en.hasMoreElements()) {
                ZipEntry ze = en.nextElement();
                String name = ze.getName();
                if (!ze.isDirectory() && name.equals(targetEntry)) {
                    ZipEntry outZe = new ZipEntry(name);
                    outZe.setTime(System.currentTimeMillis());
                    zos.putNextEntry(outZe);
                    zos.write(newBytes);
                    zos.closeEntry();
                    continue;
                }
                ZipEntry outZe = new ZipEntry(name);
                outZe.setTime(ze.getTime());
                if (ze.getMethod() == ZipEntry.STORED && ze.getSize() >= 0 && ze.getCrc() >= 0) {
                    outZe.setMethod(ZipEntry.STORED);
                    outZe.setSize(ze.getSize());
                    outZe.setCompressedSize(ze.getCompressedSize());
                    outZe.setCrc(ze.getCrc());
                }
                zos.putNextEntry(outZe);
                if (!ze.isDirectory()) {
                    InputStream is = zf.getInputStream(ze);
                    int r;
                    while ((r = is.read(buf)) != -1) zos.write(buf, 0, r);
                    is.close();
                }
                zos.closeEntry();
            }
            zos.close();
            zf.close();
            if (cbzFile.delete() && tmp.renameTo(cbzFile)) return true;
        } catch (Exception ignored) {}
        if (tmp.exists()) tmp.delete();
        return false;
    }
    public boolean writeTagsToCbz(File cbzFile, String title, List<String> tags) {
        File tmp = new File(cbzFile.getParentFile(), cbzFile.getName() + ".tmp_xml");
        try {
            ZipFile zf = new ZipFile(cbzFile);
            ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(tmp));
            Enumeration<? extends ZipEntry> en = zf.entries();
            byte[] buf = new byte[16384];
            while (en.hasMoreElements()) {
                ZipEntry ze = en.nextElement();
                String low = ze.getName().toLowerCase();
                if (!ze.isDirectory() && low.endsWith(".xml") && (low.contains("comic") || low.contains("info"))) continue;
                ZipEntry outZe = new ZipEntry(ze.getName());
                outZe.setTime(ze.getTime());
                if (ze.getMethod() == ZipEntry.STORED && ze.getSize() >= 0 && ze.getCrc() >= 0) {
                    outZe.setMethod(ZipEntry.STORED);
                    outZe.setSize(ze.getSize());
                    outZe.setCompressedSize(ze.getCompressedSize());
                    outZe.setCrc(ze.getCrc());
                }
                zos.putNextEntry(outZe);
                if (!ze.isDirectory()) {
                    InputStream is = zf.getInputStream(ze);
                    int r; while ((r = is.read(buf)) != -1) zos.write(buf, 0, r);
                    is.close();
                }
                zos.closeEntry();
            }
            ZipEntry xmlZe = new ZipEntry("ComicInfo.xml");
            byte[] xmlBytes = buildTagsXmlString(title, tags).getBytes("UTF-8");
            zos.putNextEntry(xmlZe);
            zos.write(xmlBytes);
            zos.closeEntry();
            zos.close();
            zf.close();
            if (cbzFile.delete() && tmp.renameTo(cbzFile)) return true;
        } catch (Exception ignored) {}
        if (tmp.exists()) tmp.delete();
        return false;
    }

    public boolean updateItemTags(ComicItem item, List<String> newTags) {
        try {
            File target = new File(item.path);
            String title = target.getName();
            if (target.exists() && target.isDirectory()) {
                File xml = null;
                File[] fs = target.listFiles();
                if (fs != null) for (File f : fs) { String low = f.getName().toLowerCase(); if (low.endsWith(".xml") && (low.contains("comic") || low.contains("info"))) { xml = f; break; } }
                if (xml == null) xml = new File(target, "comickinfo_custom.xml");
                writeTagsXmlFile(xml, title, newTags);
            } else if (target.exists() && target.isFile() && target.getName().toLowerCase().endsWith(".cbz")) {
                title = stripCbz(target.getName());
                if (!writeTagsToCbz(target, title, newTags)) return false;
                File sideXml = new File(target.getParentFile(), title + ".xml");
                if (sideXml.exists()) sideXml.delete();
            }
            item.tags = new ArrayList<>(newTags);
            List<ComicItem> list = loadCache();
            for (ComicItem it : list) if (item.path.equals(it.path)) it.tags = new ArrayList<>(newTags);
            saveCache(list);
            return true;
        } catch (Exception e) { return false; }
    }

    public int[] inspectXmlStats(String dirPath) {
        int[] st = new int[3];
        File root = new File(dirPath.trim());
        if (root.exists() && root.isDirectory()) inspectXmlRec(root, root, st);
        return st;
    }
    private void inspectXmlRec(File dir, File root, int[] st) {
        File[] fs = dir.listFiles(); if (fs == null) return;
        boolean ho = false, hc = false; int ic = 0; List<File> subs = new ArrayList<>();
        for (File f : fs) {
            if (f.isDirectory()) subs.add(f);
            else {
                String l = f.getName().toLowerCase();
                if (isImg(l)) ic++;
                else if (l.equals("comickinfo_custom.xml") || l.equals("comicinfo_custom.xml")) hc = true;
                else if (l.endsWith(".xml") && (l.contains("comic") || l.contains("info"))) ho = true;
            }
        }
        if (ho) st[0]++; else if (hc) st[1]++; else if (!dir.equals(root) && ic >= 2) st[2]++;
        for (File s : subs) inspectXmlRec(s, root, st);
    }
    public int overwriteCustomXmlTags(String dirPath, List<String> tags, boolean overwriteCustom) {
        return overwriteCustomXmlTags(dirPath, tags, overwriteCustom, "comickinfo_custom.xml");
    }
    public int overwriteCustomXmlTags(String dirPath, List<String> tags, boolean overwriteCustom, String fileName) {
        String cleanFn = (fileName == null || fileName.trim().isEmpty()) ? "comickinfo_custom.xml" : fileName.trim();
        if (!cleanFn.toLowerCase().endsWith(".xml")) cleanFn += ".xml";
        final String targetXmlName = cleanFn;
        File root = new File(dirPath.trim());
        if (!root.exists() || !root.isDirectory()) return 0;
        List<String> list = new ArrayList<>(tags);
        if (list.isEmpty()) list.add("g:unknown");
        return overwriteXmlRecSafe(root, root, list, overwriteCustom, targetXmlName);
    }
    private int overwriteXmlRecSafe(File dir, File root, List<String> tags, boolean overwriteCustom, String targetXmlName) {
        int cnt = 0; File[] fs = dir.listFiles(); if (fs == null) return 0;
        boolean ho = false, hc = false; int ic = 0; List<File> subs = new ArrayList<>();
        for (File f : fs) {
            if (f.isDirectory()) subs.add(f);
            else {
                String l = f.getName().toLowerCase();
                if (isImg(l)) ic++;
                if (l.equals("comickinfo_custom.xml") || l.equals("comicinfo_custom.xml")) hc = true;
                else if (l.endsWith(".xml") && (l.contains("comic") || l.contains("info"))) ho = true;
            }
        }
        if (!ho && !dir.equals(root) && ic >= 2 && (!hc || overwriteCustom)) {
            try { writeTagsXmlFile(new File(dir, targetXmlName), dir.getName(), tags); cnt++; } catch (Exception ignored) {}
        }
        for (File s : subs) cnt += overwriteXmlRecSafe(s, root, tags, overwriteCustom, targetXmlName);
        return cnt;
    }
    public int overwriteCustomXmlMulti(String dirPath, String gRaw, String wRaw, String pRaw) {
        File root = new File(dirPath.trim()); if (!root.exists() || !root.isDirectory()) return 0;
        List<String> tags = new ArrayList<>();
        for (String s : gRaw.split(",")) if (!s.trim().isEmpty()) tags.add("g:" + s.trim());
        for (String s : wRaw.split(",")) if (!s.trim().isEmpty()) tags.add("w:" + s.trim());
        for (String s : pRaw.split(",")) if (!s.trim().isEmpty()) tags.add("p:" + s.trim());
        if (tags.isEmpty()) tags.add("g:unknown");
        return overwriteXmlRec(root, root, tags);
    }
    private int overwriteXmlRec(File dir, File root, List<String> tags) {
        int cnt = 0; File[] fs = dir.listFiles(); if (fs == null) return 0; boolean hasOrigXml = false; int imgCount = 0; List<File> subs = new ArrayList<>();
        for (File f : fs) {
            if (f.isDirectory()) subs.add(f);
            else {
                String low = f.getName().toLowerCase(); if (isImg(low)) imgCount++;
                if (low.endsWith(".xml") && (low.contains("comic") || low.contains("info")) && !low.equals("comickinfo_custom.xml") && !low.equals("comicinfo_custom.xml")) hasOrigXml = true;
            }
        }
        if (!hasOrigXml && !dir.equals(root) && imgCount >= 2) { try { writeTagsXmlFile(new File(dir, "comickinfo_custom.xml"), dir.getName(), tags); cnt++; } catch (Exception ignored) {} }
        for (File s : subs) cnt += overwriteXmlRec(s, root, tags);
        return cnt;
    }
    public int deleteCustomXmlForDir(String dirPath) {
        File root = new File(dirPath.trim()); if (!root.exists() || !root.isDirectory()) return 0; return deleteXmlRec(root);
    }
    private int deleteXmlRec(File dir) {
        int cnt = 0; File[] fs = dir.listFiles(); if (fs == null) return 0;
        for (File f : fs) { if (f.isDirectory()) cnt += deleteXmlRec(f); else { String low = f.getName().toLowerCase(); if (low.contains("custom") && low.endsWith(".xml") && f.delete()) cnt++; } }
        return cnt;
    }
    public String renameItem(String oldPath, String newName) {
        try {
            File src = new File(oldPath); if (!src.exists() || newName == null || newName.trim().isEmpty()) return "";
            String clean = newName.trim().replaceAll("[\\\\/:*?\"<>|]", "_");
            if (src.isFile() && src.getName().toLowerCase().endsWith(".cbz") && !clean.toLowerCase().endsWith(".cbz")) clean += ".cbz";
            File dst = new File(src.getParentFile(), clean); if (dst.exists()) return "";
            if (src.renameTo(dst)) {
                String np = dst.getAbsolutePath(); List<ComicItem> list = loadCache();
                for (ComicItem o : list) {
                    if (o.path.equals(oldPath)) { o.path = np; o.folder = stripCbz(dst.getName()); }
                    else if (o.path.startsWith(oldPath + "/")) o.path = np + o.path.substring(oldPath.length());
                    if (o.parentPath.equals(oldPath)) o.parentPath = np;
                    else if (o.parentPath.startsWith(oldPath + "/")) o.parentPath = np + o.parentPath.substring(oldPath.length());
                }
                saveCache(list); return np;
            }
        } catch (Exception ignored) {}
        return "";
    }
    public boolean deleteItem(String targetPath) {
        try {
            File f = new File(targetPath); if (!f.exists()) return false; deleteRec(f);
            List<ComicItem> list = loadCache(), next = new ArrayList<>();
            for (ComicItem o : list) if (!o.path.equals(targetPath) && !o.path.startsWith(targetPath + "/")) next.add(o);
            saveCache(next); return true;
        } catch (Exception e) { return false; }
    }
    private void deleteRec(File f) { if (f.isDirectory()) { File[] ch = f.listFiles(); if (ch != null) for (File c : ch) deleteRec(c); } f.delete(); }
}
