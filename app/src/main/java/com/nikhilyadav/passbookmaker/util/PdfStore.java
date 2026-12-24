package com.nikhilyadav.passbookmaker.util;

import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import com.nikhilyadav.passbookmaker.PdfProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.Locale;
import java.util.UUID;

/** Shared PDF saving/sharing and temporary media file helpers. */
public final class PdfStore {
    private PdfStore() {
    }

    public static Uri writePdfToCache(Context ctx, String name, byte[] data) throws Exception {
        return PdfProvider.writeToCache(ctx, name, data);
    }

    public static File newMediaFile(Context ctx, String ext) throws Exception {
        String e = ext == null ? "" : ext.trim().toLowerCase(Locale.ROOT);
        if (e.startsWith(".")) e = e.substring(1);
        if (!e.matches("[a-z0-9]+")) e = "jpg";
        File dir = new File(ctx.getCacheDir(), "media");
        if (!dir.exists() && !dir.mkdirs()) throw new Exception("Cannot create media dir");
        File f = new File(dir, UUID.randomUUID().toString().replace("-", "") + "." + e);
        if (!f.exists() && !f.createNewFile()) throw new Exception("Cannot create media file");
        return f;
    }

    public static Uri sharePdf(Context ctx, String name, byte[] data) throws Exception {
        return writePdfToCache(ctx, name, data);
    }

    /** Saves into public Downloads on API 29+, app-scoped Downloads on API 24-28. */
    public static void savePdfToDownloads(Context ctx, String name, byte[] data) throws Exception {
        String safe = FileNames.safePdfName(name, "bank-details.pdf");
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Downloads.DISPLAY_NAME, safe);
            cv.put(MediaStore.Downloads.MIME_TYPE, "application/pdf");
            cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
            cv.put(MediaStore.Downloads.IS_PENDING, 1);
            Uri uri = ctx.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) throw new Exception("Downloads insert failed");
            OutputStream os = null;
            try {
                os = ctx.getContentResolver().openOutputStream(uri);
                if (os == null) throw new Exception("Cannot open output stream");
                os.write(data);
            } catch (Exception e) {
                try {
                    ctx.getContentResolver().delete(uri, null, null);
                } catch (Exception ignored) {
                }
                throw e;
            } finally {
                if (os != null) {
                    try {
                        os.close();
                    } catch (Exception ignored) {
                    }
                }
            }
            ContentValues done = new ContentValues();
            done.put(MediaStore.Downloads.IS_PENDING, 0);
            ctx.getContentResolver().update(uri, done, null, null);
        } else {
            File dir = ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
            if (dir == null) dir = ctx.getFilesDir();
            if (!dir.exists() && !dir.mkdirs()) throw new Exception("Cannot create Downloads dir");
            File f = new File(dir, safe);
            FileOutputStream fo = new FileOutputStream(f);
            try {
                fo.write(data);
            } finally {
                fo.close();
            }
        }
    }

    public static String downloadsPathLabel(String safeName) {
        return "Downloads/" + safeName;
    }
}
