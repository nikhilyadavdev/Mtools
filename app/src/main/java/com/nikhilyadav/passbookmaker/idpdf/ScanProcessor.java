package com.nikhilyadav.passbookmaker.idpdf;

import android.graphics.Bitmap;

/** Android Bitmap bridge for the pure-Java {@link ScanFilter}. */
public final class ScanProcessor {
    private ScanProcessor() {
    }

    /**
     * Returns a new grayscale low-ink scan bitmap using the default whiteness;
     * the source bitmap is not modified. Returns null for missing/empty input.
     */
    public static Bitmap grayscaleScan(Bitmap src) {
        return grayscaleScan(src, ScanFilter.DEFAULT_WHITENESS);
    }

    /**
     * Returns a new grayscale low-ink scan bitmap at the requested whiteness
     * (0 natural grey .. 100 pure white); the source bitmap is not modified.
     */
    public static Bitmap grayscaleScan(Bitmap src, int whiteness) {
        if (src == null || src.isRecycled()) return null;
        int width = src.getWidth();
        int height = src.getHeight();
        if (width <= 0 || height <= 0) return null;
        long count = (long) width * (long) height;
        if (count > Integer.MAX_VALUE) return null;

        int[] pixels = new int[(int) count];
        src.getPixels(pixels, 0, width, 0, 0, width, height);
        ScanFilter.grayscaleScan(pixels, width, height, whiteness);
        Bitmap out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        if (out == null) return null;
        out.setPixels(pixels, 0, width, 0, 0, width, height);
        return out;
    }
}
