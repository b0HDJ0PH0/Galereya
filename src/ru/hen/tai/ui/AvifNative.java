package ru.hen.tai.ui;

import android.graphics.Bitmap;
import java.io.*;

public class AvifNative {
    private static boolean available = false;

    static {
        try {
            System.loadLibrary("dav1d");
            System.loadLibrary("avif_jni");
            available = true;
        } catch (Throwable ignored) {
            available = false;
        }
    }

    public static boolean isAvailable() {
        return available;
    }

    public static native Bitmap decodeNative(byte[] data, int maxWidth);

    public static Bitmap decodeFile(File f, int maxWidth) {
        if (!available || f == null || !f.exists()) return null;
        try (FileInputStream fis = new FileInputStream(f)) {
            return decodeStream(fis, maxWidth);
        } catch (Exception e) {
            return null;
        }
    }

    public static Bitmap decodeStream(InputStream is, int maxWidth) {
        if (!available || is == null) return null;
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int r;
            while ((r = is.read(buf)) != -1) baos.write(buf, 0, r);
            return decodeNative(baos.toByteArray(), maxWidth);
        } catch (Exception e) {
            return null;
        }
    }
}
