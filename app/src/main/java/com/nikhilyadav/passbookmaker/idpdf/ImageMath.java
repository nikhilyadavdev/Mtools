package com.nikhilyadav.passbookmaker.idpdf;

/** Pure decode-size helper used by ImageUtils. */
public final class ImageMath {
    private ImageMath() {
    }

    /** Smallest power-of-two sample size so the longest side stays <= maxDim. */
    public static int sampleSizeFor(int w, int h, int maxDim) {
        if (maxDim <= 0) return 1;
        int longest = Math.max(w, h);
        if (longest <= 0 || longest <= maxDim) return 1;
        int sample = 1;
        while (longest / sample > maxDim) sample *= 2;
        return sample;
    }

    /**
     * Minimum normalized crop side so each side of the crop stays at least
     * 32 source pixels wide/tall. Clamped to (0, 1].
     */
    public static float minCropFraction(int width, int height) {
        if (width <= 0 || height <= 0) return 0.05f;
        float need = Math.max(32f / width, 32f / height);
        return Math.max(0.001f, Math.min(1f, need));
    }
}
