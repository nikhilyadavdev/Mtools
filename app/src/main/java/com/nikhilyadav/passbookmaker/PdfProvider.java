package com.nikhilyadav.passbookmaker;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import com.nikhilyadav.passbookmaker.util.FileNames;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.util.List;

/**
 * Read-only share/update provider plus writable camera-media provider under
 * the same authority: content://.../share/<name>, content://.../media/<name>
 * and content://.../update/<name>.
 */
public class PdfProvider extends ContentProvider {

    public static final String AUTHORITY = "com.nikhilyadav.passbookmaker.files";

    public static Uri writeToCache(Context ctx, String name, byte[] data) throws Exception {
        String safe = FileNames.safePdfName(name, "bank-details.pdf");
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
                .appendPath("share")
                .appendPath(safe)
                .build();
    }

    public static Uri uriForMedia(File file) {
        return new Uri.Builder()
                .scheme("content")
                .authority(AUTHORITY)
                .appendPath("media")
                .appendPath(file.getName())
                .build();
    }

    private File resolve(Uri uri) throws FileNotFoundException {
        List<String> segments = uri.getPathSegments();
        if (segments == null || segments.size() < 2) {
            throw new FileNotFoundException("Bad uri: " + uri);
        }
        String kind = segments.get(0);
        String name = segments.get(segments.size() - 1);
        if (!"share".equals(kind) && !"media".equals(kind) && !"update".equals(kind)) {
            throw new FileNotFoundException("Unknown kind: " + kind);
        }
        if (name == null || name.isEmpty() || name.contains("/") || name.contains("..")) {
            throw new FileNotFoundException("Bad file name");
        }
        Context ctx = getContext();
        if (ctx == null) throw new FileNotFoundException("No context");
        return new File(new File(ctx.getCacheDir(), kind), name);
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public String getType(Uri uri) {
        List<String> segments = uri.getPathSegments();
        if (segments != null && segments.size() >= 2) {
            String kind = segments.get(0);
            String name = segments.get(segments.size() - 1);
            if ("media".equals(kind)) return FileNames.mimeFor(name);
            if ("share".equals(kind)) return "application/pdf";
            if ("update".equals(kind)) return "application/vnd.android.package-archive";
        }
        return "application/octet-stream";
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File f = resolve(uri);
        String kind = uri.getPathSegments().get(0);
        if (!"media".equals(kind)) {
            return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
        }
        int flags = ParcelFileDescriptor.MODE_READ_ONLY;
        if (mode != null && mode.contains("w")) {
            File parent = f.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            flags = ParcelFileDescriptor.MODE_READ_WRITE
                    | ParcelFileDescriptor.MODE_CREATE
                    | ParcelFileDescriptor.MODE_TRUNCATE;
        }
        return ParcelFileDescriptor.open(f, flags);
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        File f;
        String fallbackName = uri.getLastPathSegment();
        try {
            f = resolve(uri);
        } catch (FileNotFoundException e) {
            f = null;
        }
        String[] cols = (projection != null)
                ? projection
                : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        String[] outCols = new String[cols.length];
        Object[] vals = new Object[cols.length];
        for (int i = 0; i < cols.length; i++) {
            String c = cols[i];
            outCols[i] = c;
            if (OpenableColumns.DISPLAY_NAME.equals(c)) {
                vals[i] = f != null ? f.getName() : fallbackName;
            } else if (OpenableColumns.SIZE.equals(c)) {
                vals[i] = (f != null && f.exists()) ? f.length() : 0L;
            } else {
                vals[i] = null;
            }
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
