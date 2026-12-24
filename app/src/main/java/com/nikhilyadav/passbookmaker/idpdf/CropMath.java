package com.nikhilyadav.passbookmaker.idpdf;

/** Pure crop-geometry operations used by CropView and unit tests. */
public final class CropMath {
    public static final int TL = 0;
    public static final int TR = 1;
    public static final int BL = 2;
    public static final int BR = 3;

    private CropMath() {
    }

    public static CropRect move(CropRect r, float dx, float dy, float minSide) {
        float min = Math.max(0.001f, Math.min(minSide, 1f));
        float w = clamp(r.right - r.left, min, 1f);
        float h = clamp(r.bottom - r.top, min, 1f);
        float left = clamp(r.left + dx, 0f, Math.max(0f, 1f - w));
        float top = clamp(r.top + dy, 0f, Math.max(0f, 1f - h));
        return new CropRect(left, top, left + w, top + h);
    }

    public static CropRect resizeCorner(CropRect r, int corner, float nx, float ny, float minSide) {
        float l = r.left;
        float t = r.top;
        float rr = r.right;
        float b = r.bottom;
        float min = Math.max(0.001f, Math.min(minSide, 1f));

        switch (corner) {
            case TL:
                l = clamp(nx, 0f, Math.max(0f, rr - min));
                t = clamp(ny, 0f, Math.max(0f, b - min));
                break;
            case TR:
                rr = clamp(nx, Math.min(1f, l + min), 1f);
                t = clamp(ny, 0f, Math.max(0f, b - min));
                break;
            case BL:
                l = clamp(nx, 0f, Math.max(0f, rr - min));
                b = clamp(ny, Math.min(1f, t + min), 1f);
                break;
            case BR:
                rr = clamp(nx, Math.min(1f, l + min), 1f);
                b = clamp(ny, Math.min(1f, t + min), 1f);
                break;
            default:
                throw new IllegalArgumentException("Unknown corner: " + corner);
        }
        return new CropRect(l, t, rr, b);
    }

    private static float clamp(float v, float lo, float hi) {
        if (hi < lo) return lo;
        return Math.max(lo, Math.min(hi, v));
    }
}
