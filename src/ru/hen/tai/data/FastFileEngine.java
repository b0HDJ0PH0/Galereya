package ru.hen.tai.data;

import android.content.*;
import android.net.Uri;
import android.os.Environment;
import android.provider.DocumentsContract;
import java.io.*;
import java.util.*;
import org.json.*;

public class FastFileEngine {
    public static class Entry {
        public String name;
        public String path;
        public boolean isDir;
        public boolean isCbz;
        public boolean isRootOnly;
        public String coverUri;
        public long mtime;
        public long size;
        public int childCount;
    }

    private static boolean showHiddenSession = false;
    public static boolean isShowHiddenSession() { return showHiddenSession; }
    public static void toggleShowHiddenSession() { showHiddenSession = !showHiddenSession; }

    public static Set<String> getHiddenPaths(Context c) {
        Set<String> res = new HashSet<>();
        try {
            JSONArray a = new JSONArray(c.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE).getString("explorer_hidden_json", "[]"));
            for (int i = 0; i < a.length(); i++) res.add(a.getString(i));
        } catch (Exception ignored) {}
        return res;
    }

    public static void addHiddenPath(Context c, String path) {
        Set<String> s = getHiddenPaths(c);
        s.add(path);
        saveHiddenPaths(c, s);
    }

    public static void saveHiddenPaths(Context c, Set<String> s) {
        JSONArray a = new JSONArray();
        for (String p : s) a.put(p);
        c.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE).edit().putString("explorer_hidden_json", a.toString()).apply();
    }

    public static List<String> getFavFolders(Context c) {
        List<String> res = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(c.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE).getString("explorer_fav_folders", "[]"));
            for (int i = 0; i < a.length(); i++) res.add(a.getString(i));
        } catch (Exception ignored) {}
        return res;
    }

    public static void toggleFavFolder(Context c, String path) {
        List<String> list = getFavFolders(c);
        if (list.contains(path)) list.remove(path);
        else list.add(path);
        JSONArray a = new JSONArray();
        for (String p : list) a.put(p);
        c.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE).edit().putString("explorer_fav_folders", a.toString()).apply();
    }

    public static List<File> detectStorageRoots(Context c) {
        List<File> roots = new ArrayList<>();
        File internal = Environment.getExternalStorageDirectory();
        if (internal != null && internal.exists()) roots.add(internal);
        File[] extDirs = c.getExternalFilesDirs(null);
        if (extDirs != null) {
            for (File f : extDirs) {
                if (f == null) continue;
                String p = f.getAbsolutePath();
                int idx = p.indexOf("/Android/");
                if (idx > 0) {
                    File root = new File(p.substring(0, idx));
                    if (root.exists() && !roots.contains(root)) roots.add(root);
                }
            }
        }
        return roots;
    }

    public static String findFirstCbzEntry(File cbz) {
        try (java.util.zip.ZipFile zf = new java.util.zip.ZipFile(cbz)) {
            java.util.Enumeration<? extends java.util.zip.ZipEntry> en = zf.entries();
            String best = null;
            while (en.hasMoreElements()) {
                java.util.zip.ZipEntry ze = en.nextElement();
                if (ze.isDirectory()) continue;
                String n = ze.getName();
                if (ComicRepo.isImg(n) && (best == null || n.compareToIgnoreCase(best) < 0)) best = n;
            }
            return best != null ? ("cbz://" + cbz.getAbsolutePath() + "::" + best) : null;
        } catch (Exception e) { return null; }
    }

    public static List<String> parseXmlTags(File xml) {
        List<String> out = new ArrayList<>();
        try {
            org.xmlpull.v1.XmlPullParser xp = android.util.Xml.newPullParser();
            try (FileInputStream fis = new FileInputStream(xml)) {
                xp.setInput(fis, "UTF-8");
                int ev = xp.getEventType();
                String curTag = "";
                while (ev != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
                    if (ev == org.xmlpull.v1.XmlPullParser.START_TAG) curTag = xp.getName().toLowerCase();
                    else if (ev == org.xmlpull.v1.XmlPullParser.TEXT) {
                        String val = xp.getText() != null ? xp.getText().trim() : "";
                        if (!val.isEmpty()) {
                            String pref = ("genre".equals(curTag) || "tag".equals(curTag) || "tags".equals(curTag)) ? "g:"
                                    : (("writer".equals(curTag) || "author".equals(curTag)) ? "w:"
                                    : (("penciller".equals(curTag) || "artist".equals(curTag)) ? "p:" : null));
                            if (pref != null) {
                                for (String part : val.split(",")) {
                                    String clean = part.trim();
                                    if (!clean.isEmpty() && !out.contains(pref + clean)) out.add(pref + clean);
                                }
                            }
                        }
                    }
                    ev = xp.next();
                }
            }
        } catch (Exception ignored) {}
        return out;
    }

    public static String findDirCoverFast(File dir) {
        File[] files = dir.listFiles();
        if (files == null || files.length == 0) return null;
        String firstImg = null;
        String firstCbz = null;
        for (File f : files) {
            if (!f.isFile()) continue;
            String n = f.getName();
            String nl = n.toLowerCase();
            if (ComicRepo.isImg(nl)) {
                if (nl.startsWith("cover.")) return "file://" + f.getAbsolutePath();
                if (firstImg == null || n.compareToIgnoreCase(new File(firstImg.substring(7)).getName()) < 0) {
                    firstImg = "file://" + f.getAbsolutePath();
                }
            } else if (nl.endsWith(".cbz") && firstCbz == null) {
                firstCbz = f.getAbsolutePath();
            }
        }
        if (firstImg != null) return firstImg;
        if (firstCbz != null) return findFirstCbzEntry(new File(firstCbz));
        return null;
    }

    public static List<Entry> listDirFast(Context ctx, String dirPath, boolean useRoot) {
        List<Entry> out = new ArrayList<>();
        Set<String> hidden = showHiddenSession ? Collections.emptySet() : getHiddenPaths(ctx);
        File dir = new File(dirPath);
        File[] files = dir.listFiles();

        if (files == null && useRoot) {
            return listDirRoot(dirPath, hidden);
        }
        if (files == null) return out;

        for (File f : files) {
            String abs = f.getAbsolutePath();
            String name = f.getName();
            if (!showHiddenSession && (name.startsWith(".") || hidden.contains(abs))) continue;
            if (f.isDirectory()) {
                String[] names = f.list();
                if (names == null || names.length == 0) continue;
                Entry e = new Entry();
                e.name = name;
                e.path = abs;
                e.isDir = true;
                e.mtime = f.lastModified();
                e.childCount = names.length;
                e.coverUri = "dir://" + abs;
                out.add(e);
            } else if (f.isFile()) {
                String nl = name.toLowerCase();
                if (ComicRepo.isImg(nl)) {
                    Entry e = new Entry();
                    e.name = name;
                    e.path = abs;
                    e.isDir = false;
                    e.mtime = f.lastModified();
                    e.size = f.length();
                    e.coverUri = "file://" + abs;
                    out.add(e);
                } else if (nl.endsWith(".cbz")) {
                    Entry e = new Entry();
                    e.name = name;
                    e.path = abs;
                    e.isDir = true;
                    e.isCbz = true;
                    e.mtime = f.lastModified();
                    e.size = f.length();
                    e.coverUri = findFirstCbzEntry(f);
                    out.add(e);
                }
            }
        }
        return out;
    }

    private static List<Entry> listDirRoot(String dirPath, Set<String> hidden) {
        List<Entry> out = new ArrayList<>();
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", "ls -1p \"" + dirPath.replace("\"", "\\\"") + "\""});
            BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.equals("./") || line.equals("../")) continue;
                boolean isDir = line.endsWith("/");
                String name = isDir ? line.substring(0, line.length() - 1) : line;
                String abs = dirPath.endsWith("/") ? (dirPath + name) : (dirPath + "/" + name);
                if (!showHiddenSession && (name.startsWith(".") || hidden.contains(abs))) continue;
                if (isDir || ComicRepo.isImg(name)) {
                    Entry e = new Entry();
                    e.name = name;
                    e.path = abs;
                    e.isDir = isDir;
                    e.isRootOnly = true;
                    out.add(e);
                }
            }
            p.waitFor();
        } catch (Exception ignored) {}
        return out;
    }

    public static File stageRootFileToCache(Context ctx, String rootPath) {
        try {
            File dir = new File(ctx.getCacheDir(), "root_stage");
            if (!dir.exists()) dir.mkdirs();
            File dst = new File(dir, new File(rootPath).getName());
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", "cp -f \"" + rootPath.replace("\"", "\\\"") + "\" \"" + dst.getAbsolutePath() + "\" && chmod 644 \"" + dst.getAbsolutePath() + "\""});
            p.waitFor();
            return dst.exists() ? dst : null;
        } catch (Exception e) { return null; }
    }

    // Кэшированный индекс тегов в памяти: сканируется один раз по ветке и мгновенно фильтруется при входе в подпапки
    private static String scannedBranchRoot = null;
    private static final Map<String, List<String>> branchTagIndex = new LinkedHashMap<>();

    public static boolean isBranchScanned(String currentDir) {
        if (scannedBranchRoot == null || currentDir == null) return false;
        return currentDir.equals(scannedBranchRoot) || currentDir.startsWith(scannedBranchRoot + "/");
    }

    public static void scanBranchTags(String rootDir) {
        branchTagIndex.clear();
        scannedBranchRoot = rootDir;
        scanXmlRecursive(new File(rootDir), 0);
    }

    private static void scanXmlRecursive(File dir, int depth) {
        if (depth > 14 || dir == null || !dir.exists()) return;
        File[] files = dir.listFiles();
        if (files == null) return;
        List<String> tags = new ArrayList<>();
        for (File f : files) {
            if (f.isFile() && f.getName().toLowerCase().endsWith(".xml")) {
                tags.addAll(parseXmlTags(f));
            }
        }
        if (!tags.isEmpty()) branchTagIndex.put(dir.getAbsolutePath(), tags);
        for (File f : files) {
            if (f.isDirectory() && !f.getName().startsWith(".")) scanXmlRecursive(f, depth + 1);
        }
    }

    public static Map<String, List<String>> getSubtreeTags(String currentDir) {
        Map<String, List<String>> sub = new LinkedHashMap<>();
        if (!isBranchScanned(currentDir)) return sub;
        for (Map.Entry<String, List<String>> en : branchTagIndex.entrySet()) {
            String p = en.getKey();
            if (p.equals(currentDir) || p.startsWith(currentDir + "/")) sub.put(p, en.getValue());
        }
        return sub;
    }

    public static boolean copyOrMove(File src, File dstDir, boolean move) {
        if (!src.exists() || !dstDir.exists()) return false;
        File dst = new File(dstDir, src.getName());
        if (move && src.renameTo(dst)) return true;
        if (src.isDirectory()) {
            if (!dst.exists() && !dst.mkdirs()) return false;
            File[] ch = src.listFiles();
            if (ch != null) for (File c : ch) copyOrMove(c, dst, move);
            if (move) src.delete();
            return true;
        }
        try (InputStream is = new FileInputStream(src); OutputStream os = new FileOutputStream(dst)) {
            byte[] buf = new byte[16384]; int r;
            while ((r = is.read(buf)) != -1) os.write(buf, 0, r);
            if (move) src.delete();
            return true;
        } catch (Exception e) { return false; }
    }
}
