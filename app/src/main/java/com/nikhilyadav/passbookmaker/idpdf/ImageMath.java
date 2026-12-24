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
}
