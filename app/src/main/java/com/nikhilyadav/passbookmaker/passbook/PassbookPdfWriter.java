package com.nikhilyadav.passbookmaker.passbook;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;

import java.io.ByteArrayOutputStream;

/** Builds the single-page A4 passbook PDF using the framework PdfDocument. */
public final class PassbookPdfWriter {
    private static final int PAGE_WIDTH_PT = 595;
    private static final int PAGE_HEIGHT_PT = 842;

    private PassbookPdfWriter() {
    }

    public static byte[] buildPdf(PassbookLayout layout, Bitmap watermark, Typeface mono)
            throws Exception {
        if (layout == null) throw new IllegalArgumentException("layout is null");
        PdfDocument doc = new PdfDocument();
        try {
            PdfDocument.PageInfo info =
                    new PdfDocument.PageInfo.Builder(PAGE_WIDTH_PT, PAGE_HEIGHT_PT, 1).create();
            PdfDocument.Page page = doc.startPage(info);
            Canvas c = page.getCanvas();
            c.drawColor(Color.WHITE);
            c.save();
            c.scale(72f / 25.4f, 72f / 25.4f);
            PassbookPageRenderer.draw(c, layout, new Paint(), watermark, mono, false);
            c.restore();
            doc.finishPage(page);

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.writeTo(out);
            return out.toByteArray();
        } finally {
            doc.close();
        }
    }
}
