package com.nikhilyadav.passbookmaker.passbook;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

import com.nikhilyadav.passbookmaker.util.A4;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;

/**
 * Draws one passbook A4 page (watermark, flipped Courier text and optional
 * preview guides). Coordinates are millimetres with origin at the page's
 * top-left corner; callers scale the canvas before calling draw().
 */
public final class PassbookPageRenderer {
    public static final float WM_WIDTH_MM = 51f;
    public static final float WM_CENTER_X_MM = 92f;
    public static final float WM_CENTER_Y_MM = 43f;
    public static final float WM_ALPHA = 0.09f;

    private static final int TEXT_COLOR = 0xFF3F3F3F;
    private static final int RED = 0xFFC62828;
    private static final int GREEN = 0xFF2E7D32;
    private static final int ORANGE = 0xFFC85A00;

    private PassbookPageRenderer() {
    }

    /** Decodes assets/baroda_watermark.webp, or null if unavailable. */
    public static Bitmap loadWatermark(Context ctx) {
        if (ctx == null) return null;
        InputStream in = null;
        try {
            in = ctx.getAssets().open("baroda_watermark.webp");
            return BitmapFactory.decodeStream(in);
        } catch (Exception e) {
            return null;
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    /** Loads the embedded Courier Prime, falling back to monospace. */
    public static Typeface loadTypeface(Context ctx) {
        if (ctx != null) {
            try {
                return Typeface.createFromAsset(ctx.getAssets(), "fonts/CourierPrime-Regular.ttf");
            } catch (Exception ignored) {
            }
        }
        return Typeface.MONOSPACE;
    }

    public static void draw(Canvas canvas, PassbookLayout layout, Paint textPaint,
                            Bitmap watermark, Typeface mono, boolean guides) {
        if (canvas == null || layout == null) return;

        if (watermark != null && watermark.getWidth() > 0 && watermark.getHeight() > 0) {
            Paint wmPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            wmPaint.setAlpha(Math.round(WM_ALPHA * 255f));
            ColorMatrix matrix = new ColorMatrix();
            matrix.setSaturation(0f);
            wmPaint.setColorFilter(new ColorMatrixColorFilter(matrix));

            canvas.save();
            canvas.translate(WM_CENTER_X_MM, WM_CENTER_Y_MM);
            canvas.rotate(180f);
            float w = WM_WIDTH_MM;
            float h = w * watermark.getHeight() / (float) watermark.getWidth();
            RectF dst = new RectF(-w / 2f, -h / 2f, w / 2f, h / 2f);
            canvas.drawBitmap(watermark, null, dst, wmPaint);
            canvas.restore();
        }

        if (guides) drawGuides(canvas, layout);

        Paint tp = textPaint == null ? new Paint() : textPaint;
        tp.reset();
        tp.setTypeface(mono == null ? Typeface.MONOSPACE : mono);
        tp.setTextSize(layout.fontSizePt * A4.MM_PER_PT);
        tp.setColor(TEXT_COLOR);
        tp.setTextAlign(Paint.Align.LEFT);
        tp.setAntiAlias(true);

        List<String> rows = layout.rows;
        if (rows != null) {
            for (int i = 0; i < rows.size(); i++) {
                canvas.save();
                canvas.translate(layout.rightEdgeMm, layout.rowBaselineFromTopMm(i));
                canvas.rotate(180f);
                canvas.drawText(rows.get(i), 0f, 0f, tp);
                canvas.restore();
            }
        }

        if (guides) drawGuideLabels(canvas, layout);
    }

    private static void drawGuides(Canvas canvas, PassbookLayout layout) {
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setStyle(Paint.Style.FILL);

        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(0.35f);
        stroke.setPathEffect(new DashPathEffect(new float[]{1.6f, 1.0f}, 0f));

        // Red 8.5 cm zone: full usable width from page top down to 85 mm.
        RectF red = new RectF(PassbookLayoutEngine.LEFT, 0f,
                PassbookLayoutEngine.PAGE_W - PassbookLayoutEngine.RIGHT,
                PassbookLayoutEngine.LIMIT_FROM_TOP);
        fill.setColor(0x14C62828);
        canvas.drawRect(red, fill);
        stroke.setColor(RED);
        canvas.drawRect(red, stroke);

        // Green text footprint.
        float usedLeft = layout.rightEdgeMm - layout.usedWidthMm;
        if (usedLeft < PassbookLayoutEngine.LEFT) usedLeft = PassbookLayoutEngine.LEFT;
        float textBottom = Math.max(PassbookLayoutEngine.TOP, layout.textBottomMm);
        RectF used = new RectF(usedLeft, PassbookLayoutEngine.TOP,
                layout.rightEdgeMm, textBottom);
        fill.setColor(0x0F2E7D32);
        canvas.drawRect(used, fill);
        Paint solid = new Paint(Paint.ANTI_ALIAS_FLAG);
        solid.setStyle(Paint.Style.STROKE);
        solid.setStrokeWidth(0.35f);
        solid.setColor(GREEN);
        canvas.drawRect(used, solid);

        // Orange free space below the text down to the bottom margin.
        if (layout.freeHeightMm > 3f) {
            float freeBottom = PassbookLayoutEngine.PAGE_H - PassbookLayoutEngine.BOTTOM;
            RectF free = new RectF(PassbookLayoutEngine.LEFT, textBottom,
                    PassbookLayoutEngine.PAGE_W - PassbookLayoutEngine.RIGHT, freeBottom);
            fill.setColor(0x12C85A00);
            canvas.drawRect(free, fill);
            stroke.setColor(ORANGE);
            canvas.drawRect(free, stroke);
        }
    }

    private static void drawGuideLabels(Canvas canvas, PassbookLayout layout) {
        Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
        label.setTextSize(2.2f);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setTextAlign(Paint.Align.LEFT);

        label.setColor(RED);
        canvas.drawText("8.5 cm limit (page top se)", 57f, 3.2f, label);

        if (layout.freeHeightMm > 3f) {
            label.setColor(ORANGE);
            String text = String.format(Locale.US, "Neeche bacha space: %.1f cm",
                    layout.freeHeightMm / 10f);
            canvas.drawText(text, 57f, 279.5f, label);
        }
    }
}
