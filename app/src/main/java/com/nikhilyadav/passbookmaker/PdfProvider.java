package com.nikhilyadav.passbookmaker;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;

/**
 * Minimal read-only ContentProvider that exposes the generated PDF files
 * from the app cache so they can be shared through the Android share sheet.
 */
public class PdfProvider extends ContentProvider {

    public static final String AUTHORITY = "com.nikhilyadav.passbookmaker.files";

    public static Uri writeToCache(Context ctx, String name, byte[] data) throws Exception {
        String safe = (name == null || name.trim().isEmpty()) ? "bank-details.pdf" : name.trim();
        safe = safe.replaceAll("[^A-Za-z0-9._-]", "_");
        if (!safe.toLowerCase().endsWith(".pdf")) safe = safe + ".pdf";
        File dir = new File(ctx.getCacheDir(), "share");
        if (!dir.exists() && !dir.mkdirs()) throw new Exception("Cannot create cache dir");
        File f = new File(dir, safe);
        FileOutputStream fo = new FileOutputStream(f);
        try {
            fo.write(data);
        } finally {
            fo.close();
        }
        return new Uri.Builder()
                .scheme("content")
                .authority(AUTHORITY)
                .appendPath(safe)
                .build();
    }

    private File fileFor(Uri uri) {
        String name = uri.getLastPathSegment();
        if (name == null || name.isEmpty()) name = "bank-details.pdf";
        return new File(new File(getContext().getCacheDir(), "share"), name);
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public String getType(Uri uri) {
        return "application/pdf";
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        return ParcelFileDescriptor.open(fileFor(uri), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        File f = fileFor(uri);
        String[] cols = (projection != null)
                ? projection
                : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        String[] outCols = new String[cols.length];
        Object[] vals = new Object[cols.length];
        for (int i = 0; i < cols.length; i++) {
            String c = cols[i];
            outCols[i] = c;
            if (OpenableColumns.DISPLAY_NAME.equals(c)) vals[i] = f.getName();
            else if (OpenableColumns.SIZE.equals(c)) vals[i] = f.length();
            else vals[i] = null;
        }
        MatrixCursor cur = new MatrixCursor(outCols, 1);
        cur.addRow(vals);
        return cur;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}
