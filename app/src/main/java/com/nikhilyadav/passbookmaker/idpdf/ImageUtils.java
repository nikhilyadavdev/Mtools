package com.nikhilyadav.passbookmaker.idpdf;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;

import java.io.Closeable;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

/** Image decode, EXIF correction, rotation, crop and temp-file helpers. */
public final class ImageUtils {
    private ImageUtils() {
    }

    public static Bitmap decodeUri(Context ctx, Uri uri, int maxDim) throws IOException {
        if (ctx == null || uri == null) throw new IOException("Missing image uri");

        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        InputStream in = ctx.getContentResolver().openInputStream(uri);
        if (in == null) throw new IOException("Cannot open image");
        try {
            BitmapFactory.decodeStream(in, null, bounds);
        } finally {
            closeQuietly(in);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new IOException("Invalid image");
        }

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = ImageMath.sampleSizeFor(bounds.outWidth, bounds.outHeight, maxDim);
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        in = ctx.getContentResolver().openInputStream(uri);
        if (in == null) throw new IOException("Cannot open image");
        Bitmap decoded;
        try {
            decoded = BitmapFactory.decodeStream(in, null, opts);
        } finally {
            closeQuietly(in);
        }
        if (decoded == null) throw new IOException("Image decode failed");

        int orientation = ExifInterface.ORIENTATION_NORMAL;
        InputStream exifIn = null;
        try {
            exifIn = ctx.getContentResolver().openInputStream(uri);
            if (exifIn != null) {
                ExifInterface exif = new ExifInterface(exifIn);
                orientation = exif.getAttributeInt(
                        ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            }
        } catch (Exception ignored) {
        } finally {
            closeQuietly(exifIn);
        }
        return applyOrientation(decoded, orientation);
    }

    public static Bitmap decodeFile(String path, int maxDim) throws IOException {
        if (path == null) throw new IOException("Missing image path");

        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new IOException("Invalid image");
        }

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = ImageMath.sampleSizeFor(bounds.outWidth, bounds.outHeight, maxDim);
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap decoded = BitmapFactory.decodeFile(path, opts);
        if (decoded == null) throw new IOException("Image decode failed");

        int orientation = ExifInterface.ORIENTATION_NORMAL;
        try {
            ExifInterface exif = new ExifInterface(path);
            orientation = exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        } catch (Exception ignored) {
        }
        return applyOrientation(decoded, orientation);
    }

    private static Bitmap applyOrientation(Bitmap src, int orientation) {
        Matrix m = new Matrix();
        switch (orientation) {
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:
                m.setScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_ROTATE_180:
                m.setRotate(180f);
                break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL:
                m.setScale(1f, -1f);
                break;
            case ExifInterface.ORIENTATION_TRANSPOSE:
                m.setRotate(90f);
                m.postScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_ROTATE_90:
                m.setRotate(90f);
                break;
            case ExifInterface.ORIENTATION_TRANSVERSE:
                m.setRotate(270f);
                m.postScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_ROTATE_270:
                m.setRotate(270f);
                break;
            default:
                return src;
        }
        Bitmap out = Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), m, true);
        if (out != src) src.recycle();
        return out;
    }

    /** Rotates 90 degrees clockwise and recycles the source when a new bitmap is made. */
    public static Bitmap rotateClockwise(Bitmap src) {
        if (src == null) return null;
        Matrix m = new Matrix();
        m.setRotate(90f);
        Bitmap out;
        try {
            out = Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), m, true);
        } catch (OutOfMemoryError e) {
            return src;
        }
        if (out == null) return src;
        if (out != src) src.recycle();
        return out;
    }

    public static Bitmap crop(Bitmap src, CropRect r) {
        if (src == null) throw new IllegalArgumentException("src is null");
        if (r == null) r = CropRect.full();
        int w = src.getWidth();
        int h = src.getHeight();
        int left = clamp(Math.round(r.left * w), 0, w - 1);
        int top = clamp(Math.round(r.top * h), 0, h - 1);
        int right = clamp(Math.round(r.right * w), left + 1, w);
        int bottom = clamp(Math.round(r.bottom * h), top + 1, h);
        if (left == 0 && top == 0 && right == w && bottom == h) {
            Bitmap copy = src.copy(Bitmap.Config.ARGB_8888, false);
            if (copy != null) return copy;
        }
        return Bitmap.createBitmap(src, left, top, right - left, bottom - top);
    }

    public static String saveTempPng(Context ctx, Bitmap bmp, String namePrefix) throws IOException {
        if (ctx == null || bmp == null) throw new IOException("Nothing to save");
        File dir = new File(ctx.getCacheDir(), "idpdf");
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("Cannot create temp dir");
        String prefix = namePrefix == null ? "" : namePrefix.replaceAll("[^A-Za-z0-9_-]", "");
        if (prefix.isEmpty()) prefix = "img";
        File f = new File(dir, prefix + "_" + UUID.randomUUID().toString().replace("-", "") + ".png");
        FileOutputStream fo = null;
        try {
            fo = new FileOutputStream(f);
            if (!bmp.compress(Bitmap.CompressFormat.PNG, 100, fo)) {
                throw new IOException("PNG save failed");
            }
            fo.flush();
        } finally {
            if (fo != null) {
                try {
                    fo.close();
                } catch (IOException ignored) {
                }
            }
        }
        return f.getAbsolutePath();
    }

    public static Bitmap loadBitmap(String path) {
        if (path == null) return null;
        try {
            return BitmapFactory.decodeFile(path);
        } catch (Exception e) {
            return null;
        }
    }

    /** Deletes temporary images from cacheDir/idpdf and cacheDir/media. */
    public static void clearSession(Context ctx) {
        if (ctx == null) return;
        deleteChildren(new File(ctx.getCacheDir(), "idpdf"));
        deleteChildren(new File(ctx.getCacheDir(), "media"));
    }

    private static void deleteChildren(File dir) {
        if (dir == null) return;
        if (!dir.exists()) {
            dir.mkdirs();
            return;
        }
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                deleteRecursive(f);
            }
        }
        if (!dir.exists()) dir.mkdirs();
    }

    private static void deleteRecursive(File f) {
        if (f == null) return;
        if (f.isDirectory()) {
            File[] children = f.listFiles();
            if (children != null) {
                for (File c : children) deleteRecursive(c);
            }
        }
        f.delete();
    }

    private static int clamp(int v, int lo, int hi) {
        if (hi < lo) return lo;
        return Math.max(lo, Math.min(hi, v));
    }

    private static void closeQuietly(Closeable c) {
        if (c != null) {
            try {
                c.close();
            } catch (IOException ignored) {
            }
        }
    }
}
