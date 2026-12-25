package com.nikhilyadav.passbookmaker.idpdf;

/**
 * Pure-Java document scan filter for the Image to A4 PDF tool.
 *
 * <p>Converts ARGB pixels to a neutral grayscale "low ink" scan: estimates
 * the paper illumination from bright pixels, flattens warm/yellow tint and
 * shadows, snaps near-white paper to pure white and contrast-stretches text
 * while keeping photo midtones visible. No Android or third-party imports so
 * the core can be unit-tested on a plain JVM.</p>
 */
public final class ScanFilter {
    /** Default whiteness: softer than pure-white max, adjustable by the UI slider. */
    public static final int DEFAULT_WHITENESS = 55;
    private static final int CELL = 8;

    private ScanFilter() {
    }

    /** Rewrites {@code pixels} as a grayscale scan using {@link #DEFAULT_WHITENESS}. */
    public static void grayscaleScan(int[] pixels, int width, int height) {
        grayscaleScan(pixels, width, height, DEFAULT_WHITENESS);
    }

    /**
     * Rewrites {@code pixels} in place as a grayscale low-ink scan.
     * {@code whiteness} is clamped to 0..100 (0 natural grey, 100 pure white).
     * Invalid arguments are ignored safely.
     */
    public static void grayscaleScan(int[] pixels, int width, int height, int whiteness) {
        if (pixels == null || width <= 0 || height <= 0) return;
        long totalLong = (long) width * (long) height;
        if (totalLong > Integer.MAX_VALUE || pixels.length < (int) totalLong) return;
        int total = (int) totalLong;

        int w = Math.max(0, Math.min(100, whiteness));
        double s = w / 100.0;

        byte[] gray = new byte[total];
        int[] hist = new int[256];
        for (int i = 0; i < total; i++) {
            int p = pixels[i];
            int r = (p >> 16) & 0xFF;
            int g = (p >> 8) & 0xFF;
            int b = p & 0xFF;
            int y = (77 * r + 150 * g + 29 * b + 128) >> 8;
            if (y < 0) y = 0;
            else if (y > 255) y = 255;
            gray[i] = (byte) y;
            hist[y]++;
        }

        int p30 = percentile(hist, total, 30);
        int p90 = percentile(hist, total, 90);
        if (p90 < 140) {
            writeGrayscale(pixels, gray, total);
            return;
        }

        int lo = p30;
        int hi = p90;
        int range = hi - lo;
        if (range < 1) range = 1;

        int gw = (width + CELL - 1) / CELL;
        int gh = (height + CELL - 1) / CELL;
        double[] num = new double[gw * gh];
        double[] den = new double[gw * gh];

        for (int y = 0; y < height; y++) {
            int gy = y / CELL;
            int row = y * width;
            for (int x = 0; x < width; x++) {
                int v = gray[row + x] & 0xFF;
                double t = (v - lo) / (double) range;
                if (t <= 0.0) continue;
                if (t >= 1.0) t = 1.0;
                double wt = t * t * (3.0 - 2.0 * t);
                int cell = gy * gw + (x / CELL);
                num[cell] += v * wt;
                den[cell] += wt;
            }
        }

        int radius = Math.max(2, Math.min(32, Math.min(gw, gh) / 5));
        double[] numBlur = boxBlur(num, gw, gh, radius);
        double[] denBlur = boxBlur(den, gw, gh, radius);
        double fallback = p90;
        double[] bgGrid = new double[gw * gh];
        for (int i = 0; i < bgGrid.length; i++) {
            double bg = denBlur[i] > 1e-4 ? numBlur[i] / denBlur[i] : fallback;
            if (bg < 120.0) bg = 120.0;
            else if (bg > 255.0) bg = 255.0;
            bgGrid[i] = bg;
        }

        int[] xs0 = new int[width];
        int[] xs1 = new int[width];
        double[] xw = new double[width];
        for (int x = 0; x < width; x++) {
            double gx = (x + 0.5) / CELL - 0.5;
            if (gx < 0.0) gx = 0.0;
            else if (gx > gw - 1) gx = gw - 1;
            int x0 = (int) Math.floor(gx);
            if (x0 < 0) x0 = 0;
            if (x0 > gw - 1) x0 = gw - 1;
            xs0[x] = x0;
            xs1[x] = Math.min(gw - 1, x0 + 1);
            xw[x] = gx - x0;
        }
        int[] ys0 = new int[height];
        int[] ys1 = new int[height];
        double[] yw = new double[height];
        for (int y = 0; y < height; y++) {
            double gy = (y + 0.5) / CELL - 0.5;
            if (gy < 0.0) gy = 0.0;
            else if (gy > gh - 1) gy = gh - 1;
            int y0 = (int) Math.floor(gy);
            if (y0 < 0) y0 = 0;
            if (y0 > gh - 1) y0 = gh - 1;
            ys0[y] = y0;
            ys1[y] = Math.min(gh - 1, y0 + 1);
            yw[y] = gy - y0;
        }

        double black = 40.0 + 15.0 * s;
        double white = 255.0 - 25.0 * s;
        double gamma = 1.0 + 0.03 * s;
        double high = (s - 0.5) / 0.5;
        if (high < 0.0) high = 0.0;
        else if (high > 1.0) high = 1.0;
        double smooth = high * high * (3.0 - 2.0 * high);
        double whiteSnap = 0.985 - 0.065 * smooth;
        double blackSnap = 0.02 + 0.03 * s;
        int[] lut = new int[256];
        for (int v = 0; v < 256; v++) {
            double t = (v - black) / (white - black);
            if (t < 0.0) t = 0.0;
            else if (t > 1.0) t = 1.0;
            t = Math.pow(t, gamma);
            if (t > whiteSnap) t = 1.0;
            else if (t < blackSnap) t = 0.0;
            int out = (int) Math.round(t * 255.0);
            if (out < 0) out = 0;
            else if (out > 255) out = 255;
            lut[v] = out;
        }

        double strength = s;
        for (int y = 0; y < height; y++) {
            int y0 = ys0[y];
            int y1 = ys1[y];
            double fy = yw[y];
            int rowY0 = y0 * gw;
            int rowY1 = y1 * gw;
            int row = y * width;
            for (int x = 0; x < width; x++) {
                int x0 = xs0[x];
                int x1 = xs1[x];
                double fx = xw[x];
                double top = bgGrid[rowY0 + x0] * (1.0 - fx) + bgGrid[rowY0 + x1] * fx;
                double bottom = bgGrid[rowY1 + x0] * (1.0 - fx) + bgGrid[rowY1 + x1] * fx;
                double bg = top * (1.0 - fy) + bottom * fy;
                if (bg < 120.0) bg = 120.0;
                else if (bg > 255.0) bg = 255.0;

                int v = gray[row + x] & 0xFF;
                double flat = v * 255.0 / bg;
                if (flat < 0.0) flat = 0.0;
                else if (flat > 255.0) flat = 255.0;
                double mixed = v + (flat - v) * strength;
                int idx = (int) (mixed + 0.5);
                if (idx < 0) idx = 0;
                else if (idx > 255) idx = 255;
                int out = lut[idx];
                pixels[row + x] = 0xFF000000 | (out << 16) | (out << 8) | out;
            }
        }
    }

    private static void writeGrayscale(int[] pixels, byte[] gray, int total) {
        for (int i = 0; i < total; i++) {
            int v = gray[i] & 0xFF;
            pixels[i] = 0xFF000000 | (v << 16) | (v << 8) | v;
        }
    }

    private static int percentile(int[] hist, int total, int pct) {
        long target = ((long) total * pct + 99L) / 100L;
        long acc = 0;
        for (int i = 0; i < 256; i++) {
            acc += hist[i];
            if (acc >= target) return i;
        }
        return 255;
    }

    private static double[] boxBlur(double[] src, int w, int h, int radius) {
        double[] tmp = new double[src.length];
        double[] out = new double[src.length];
        double win = 2 * radius + 1;

        for (int y = 0; y < h; y++) {
            int row = y * w;
            double sum = 0.0;
            for (int k = -radius; k <= radius; k++) {
                sum += src[row + clamp(k, 0, w - 1)];
            }
            for (int x = 0; x < w; x++) {
                tmp[row + x] = sum / win;
                sum -= src[row + clamp(x - radius, 0, w - 1)];
                sum += src[row + clamp(x + radius + 1, 0, w - 1)];
            }
        }

        for (int x = 0; x < w; x++) {
            double sum = 0.0;
            for (int k = -radius; k <= radius; k++) {
                sum += tmp[clamp(k, 0, h - 1) * w + x];
            }
            for (int y = 0; y < h; y++) {
                out[y * w + x] = sum / win;
                sum -= tmp[clamp(y - radius, 0, h - 1) * w + x];
                sum += tmp[clamp(y + radius + 1, 0, h - 1) * w + x];
            }
        }
        return out;
    }

    private static int clamp(int v, int lo, int hi) {
        if (v < lo) return lo;
        if (v > hi) return hi;
        return v;
    }
}
