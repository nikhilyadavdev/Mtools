package com.nikhilyadav.passbookmaker.passbook;

import com.nikhilyadav.passbookmaker.util.A4;

import java.util.List;

/** Immutable result of fitting the passbook text block into the 8.5 cm band. */
public final class PassbookLayout {
    private static final float TOP_MM = 15f;

    public final List<String> rows;
    public final float fontSizePt;
    public final float lineHeightMm;
    public final float textHeightMm;
    public final float textBottomMm;
    public final float usedWidthMm;
    public final float freeHeightMm;
    public final float rightEdgeMm;
    public final boolean insideLimit;

    public PassbookLayout(List<String> rows,
                          float fontSizePt,
                          float lineHeightMm,
                          float textHeightMm,
                          float textBottomMm,
                          float usedWidthMm,
                          float freeHeightMm,
                          float rightEdgeMm,
                          boolean insideLimit) {
        this.rows = rows;
        this.fontSizePt = fontSizePt;
        this.lineHeightMm = lineHeightMm;
        this.textHeightMm = textHeightMm;
        this.textBottomMm = textBottomMm;
        this.usedWidthMm = usedWidthMm;
        this.freeHeightMm = freeHeightMm;
        this.rightEdgeMm = rightEdgeMm;
        this.insideLimit = insideLimit;
    }

    /**
     * Vertical position of a row's 180-degree baseline, measured in mm from the
     * page top edge. Row 0 is the bottom-most visual row, matching the PDF order.
     */
    public float rowBaselineFromTopMm(int index) {
        double fs = fontSizePt;
        double lineHeightPt = 1.35d * fs;
        double baselinePt = (lineHeightPt - 0.786d * fs) / 2.0d + 0.629d * fs;
        double y = TOP_MM
                + (rows.size() - 1 - index) * (double) lineHeightMm
                + baselinePt * (double) A4.MM_PER_PT;
        return (float) y;
    }
}
