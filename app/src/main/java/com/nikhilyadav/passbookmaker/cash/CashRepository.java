package com.nikhilyadav.passbookmaker.cash;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * Stores Cash Counter state in internal app files ("cash_counter.json"),
 * which survive app updates and are removed only on uninstall/clear data.
 * Writes go through a temp file and rotate the previous file to ".bak" so a
 * corrupt/partial write can fall back safely.
 */
public final class CashRepository {
    private static final String FILE_NAME = "cash_counter.json";

    private final Context appContext;

    public CashRepository(Context context) {
        appContext = context.getApplicationContext();
    }

    public CashStoreData load() {
        File dir = appContext.getFilesDir();
        if (dir == null) return new CashStoreData();
        CashStoreData data = readFile(new File(dir, FILE_NAME));
        if (data != null) return data;
        data = readFile(new File(dir, FILE_NAME + ".bak"));
        if (data != null) return data;
        return new CashStoreData();
    }

    public boolean save(CashStoreData data) {
        File dir = appContext.getFilesDir();
        if (dir == null) return false;
        if (!dir.exists() && !dir.mkdirs()) return false;

        byte[] bytes;
        try {
            bytes = CashCodec.encode(data == null ? new CashStoreData() : data)
                    .getBytes("UTF-8");
        } catch (Exception e) {
            return false;
        }

        File main = new File(dir, FILE_NAME);
        File backup = new File(dir, FILE_NAME + ".bak");
        File temp = new File(dir, FILE_NAME + ".tmp");
        if (!writeBytes(temp, bytes)) {
            temp.delete();
            return false;
        }

        if (main.exists()) {
            backup.delete();
            if (!main.renameTo(backup)) {
                backup.delete();
            }
        }
        if (temp.renameTo(main)) {
            return true;
        }
        if (!main.exists() && backup.exists()) backup.renameTo(main);
        temp.delete();
        return false;
    }

    private CashStoreData readFile(File file) {
        if (file == null || !file.isFile()) return null;
        FileInputStream in = null;
        try {
            in = new FileInputStream(file);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = in.read(buffer)) != -1) {
                out.write(buffer, 0, count);
            }
            return CashCodec.decode(new String(out.toByteArray(), "UTF-8"));
        } catch (Exception e) {
            return null;
        } finally {
            closeQuietly(in);
        }
    }

    private static boolean writeBytes(File file, byte[] bytes) {
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(file);
            out.write(bytes);
            out.flush();
            try {
                out.getFD().sync();
            } catch (IOException ignored) {
                // Best-effort durability; data is still written.
            }
            out.close();
            out = null;
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            closeQuietly(out);
        }
    }

    private static void closeQuietly(java.io.Closeable closeable) {
        if (closeable == null) return;
        try {
            closeable.close();
        } catch (IOException ignored) {
        }
    }
}
