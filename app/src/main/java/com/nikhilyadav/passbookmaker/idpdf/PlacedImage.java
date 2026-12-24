package com.nikhilyadav.passbookmaker.idpdf;

/** A cropped image placed on the A4 page in millimetres. */
public final class PlacedImage {
    public final String path;
    public final float aspect; // width / height
    public float xMm;
    public float yMm;
    public float wMm;
    public float hMm;

    public PlacedImage(String path, float aspect, float wMm) {
        if (!(aspect > 0f) || Float.isInfinite(aspect) || Float.isNaN(aspect)) {
            throw new IllegalArgumentException("aspect must be positive: " + aspect);
        }
        this.path = path;
        this.aspect = aspect;
        setWidth(wMm);
    }

    public void setWidth(float w) {
        this.wMm = w;
        this.hMm = w / aspect;
    }
}
