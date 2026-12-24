package com.nikhilyadav.passbookmaker.idpdf;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.pdf.PdfDocument;

import com.nikhilyadav.passbookmaker.util.A4;

import java.io.ByteArrayOutputStream;
import java.util.List;

/** Builds a single-page A4 PDF from arranged images (no watermark). */
public final class ImagePdfWriter {
    private static final int PAGE_WIDTH_PT = 595;
    private static final int PAGE_HEIGHT_PT = 842;

    private ImagePdfWriter() {
    }

    public static byte[] buildPdf(List<PlacedImage> items, List<Bitmap> bitmaps)
            throws Exception {
        if (items == null || bitmaps == null) {
            throw new IllegalArgumentException("Missing arranged images");
        }
        PdfDocument doc = new PdfDocument();
        try {
            PdfDocument.PageInfo info =
                    new PdfDocument.PageInfo.Builder(PAGE_WIDTH_PT, PAGE_HEIGHT_PT, 1).create();
            PdfDocument.Page page = doc.startPage(info);
            Canvas canvas = page.getCanvas();
            canvas.drawColor(Color.WHITE);

            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            canvas.save();
            canvas.scale(72f / 25.4f, 72f / 25.4f);
            canvas.clipRect(new RectF(0f, 0f, A4.WIDTH_MM, A4.HEIGHT_MM));

            int count = Math.min(items.size(), bitmaps.size());
            for (int i = 0; i < count; i++) {
                PlacedImage item = items.get(i);
                Bitmap bitmap = bitmaps.get(i);
                if (item == null || bitmap == null || bitmap.isRecycled()) continue;
                RectF dst = new RectF(item.xMm, item.yMm,
                        item.xMm + item.wMm, item.yMm + item.hMm);
                canvas.drawBitmap(bitmap, null, dst, paint);
            }

            canvas.restore();
            doc.finishPage(page);

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.writeTo(out);
            return out.toByteArray();
        } finally {
            doc.close();
        }
    }
}
