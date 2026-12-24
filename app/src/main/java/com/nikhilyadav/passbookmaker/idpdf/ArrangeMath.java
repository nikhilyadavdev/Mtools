package com.nikhilyadav.passbookmaker.idpdf;

import com.nikhilyadav.passbookmaker.util.A4;

import java.util.List;

/** Pure A4 arrangement geometry: placement, presets, move and corner resize. */
public final class ArrangeMath {
    public static final float PAGE_W = A4.WIDTH_MM;
    public static final float PAGE_H = A4.HEIGHT_MM;
    public static final float MIN_W = 10f;
    public static final float GAP = 8f;
    public static final float MARGIN_X = 10f;
    public static final float MARGIN_TOP = 15f;

    public static final int TL = 0;
    public static final int TR = 1;
    public static final int BL = 2;
    public static final int BR = 3;

    private static final float MAX_HEIGHT = PAGE_H - MARGIN_TOP - 15f; // 267 mm

    private ArrangeMath() {
    }

    public static void moveTo(PlacedImage p, float x, float y) {
        float maxX = Math.max(0f, PAGE_W - p.wMm);
        float maxY = Math.max(0f, PAGE_H - p.hMm);
        p.xMm = clamp(x, 0f, maxX);
        p.yMm = clamp(y, 0f, maxY);
    }

    /** Default layout: 1 image centred at 120 mm; 2 images side by side in 91 mm slots. */
    public static void reset(List<PlacedImage> images) {
        if (images == null || images.isEmpty()) return;
        if (images.size() == 1) {
            PlacedImage p = images.get(0);
            float w = Math.min(120f, (PAGE_H - MARGIN_TOP) * p.aspect);
            p.setWidth(w);
            p.xMm = (PAGE_W - w) / 2f;
            p.yMm = MARGIN_TOP;
            return;
        }
        for (int i = 0; i < images.size(); i++) {
            PlacedImage p = images.get(i);
            float slotX = MARGIN_X + i * (91f + GAP); // 10, 109
            float w = Math.min(91f, MAX_HEIGHT * p.aspect);
            p.setWidth(w);
            p.xMm = slotX + (91f - w) / 2f;
            p.yMm = MARGIN_TOP;
        }
    }

    /** Side-by-side reset when stack=false; stacked and centred when stack=true. */
    public static void autoLayout(List<PlacedImage> images, boolean stack) {
        if (images == null || images.isEmpty()) return;
        if (!stack) {
            reset(images);
            return;
        }
        int n = images.size();
        float perImageHeight = (MAX_HEIGHT - GAP * (n - 1)) / n;
        float y = MARGIN_TOP;
        for (int i = 0; i < n; i++) {
            PlacedImage p = images.get(i);
            float w = Math.min(120f, perImageHeight * p.aspect);
            p.setWidth(w);
            p.xMm = (PAGE_W - w) / 2f;
            p.yMm = y;
            y += p.hMm + GAP;
        }
    }

    /**
     * Resize from a corner handle. The opposite corner stays anchored, aspect
     * is preserved, width never drops below 10 mm (when room allows), and the
     * result always stays inside the A4 page.
     */
    public static void resizeCorner(PlacedImage p, int corner, float pointerX, float pointerY) {
        float ax;
        float ay;
        boolean anchorLeft;
        boolean anchorTop;
        float hx; // outward horizontal distance from anchor (mm)
        float vy; // outward vertical distance from anchor (mm)

        switch (corner) {
            case BR:
                ax = p.xMm;
                ay = p.yMm;
                anchorLeft = true;
                anchorTop = true;
                hx = pointerX - ax;
                vy = pointerY - ay;
                break;
            case TR:
                ax = p.xMm;
                ay = p.yMm + p.hMm;
                anchorLeft = true;
                anchorTop = false;
                hx = pointerX - ax;
                vy = ay - pointerY;
                break;
            case BL:
                ax = p.xMm + p.wMm;
                ay = p.yMm;
                anchorLeft = false;
                anchorTop = true;
                hx = ax - pointerX;
                vy = pointerY - ay;
                break;
            case TL:
                ax = p.xMm + p.wMm;
                ay = p.yMm + p.hMm;
                anchorLeft = false;
                anchorTop = false;
                hx = ax - pointerX;
                vy = ay - pointerY;
                break;
            default:
                throw new IllegalArgumentException("Unknown corner: " + corner);
        }

        float a = p.aspect;
        float desired = (Math.abs(hx) >= Math.abs(vy) * a) ? hx : vy * a;

        float horizontalRoom = anchorLeft ? (PAGE_W - ax) : ax;
        float verticalRoom = anchorTop ? ((PAGE_H - ay) * a) : (ay * a);
        float maxW = Math.max(0f, Math.min(horizontalRoom, verticalRoom));
        float minW = Math.min(MIN_W, maxW);
        float w = clamp(desired, minW, maxW);

        p.setWidth(w);
        switch (corner) {
            case BR:
                p.xMm = ax;
                p.yMm = ay;
                break;
            case TR:
                p.xMm = ax;
                p.yMm = ay - p.hMm;
                break;
            case BL:
                p.xMm = ax - p.wMm;
                p.yMm = ay;
                break;
            case TL:
                p.xMm = ax - p.wMm;
                p.yMm = ay - p.hMm;
                break;
            default:
                throw new IllegalArgumentException("Unknown corner: " + corner);
        }
    }

    private static float clamp(float v, float lo, float hi) {
        if (hi < lo) return lo;
        return Math.max(lo, Math.min(hi, v));
    }
}
