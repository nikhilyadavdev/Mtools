package com.nikhilyadav.passbookmaker.idpdf;

/** Normalised crop rectangle within an image (0..1 on both axes). */
public final class CropRect {
    public float left;
    public float top;
    public float right;
    public float bottom;

    public CropRect(float left, float top, float right, float bottom) {
        this.left = left;
        this.top = top;
        this.right = right;
        this.bottom = bottom;
    }

    public static CropRect full() {
        return new CropRect(0f, 0f, 1f, 1f);
    }

    public CropRect copy() {
        return new CropRect(left, top, right, bottom);
    }
}
