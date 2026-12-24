package com.nikhilyadav.passbookmaker.idpdf;

import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.View;

import com.nikhilyadav.passbookmaker.BaseToolActivity;
import com.nikhilyadav.passbookmaker.R;

import java.util.ArrayList;
import java.util.List;

/** Arrange one or two cropped images on an A4 page and export the PDF. */
public class ArrangeActivity extends BaseToolActivity {
    public static final String EXTRA_FRONT_PATH = "front_path";
    public static final String EXTRA_BACK_PATH = "back_path";

    private final List<PlacedImage> items = new ArrayList<PlacedImage>();
    private final List<Bitmap> bitmaps = new ArrayList<Bitmap>();
    private ArrangeView arrangeView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_arrange);
        bindToolbar(getString(R.string.arrange_title),
                getString(R.string.arrange_subtitle),
                getString(R.string.arrange_badge));

        arrangeView = findViewById(R.id.arrange_view);
        Intent intent = getIntent();
        if (intent != null) {
            addImage(intent.getStringExtra(EXTRA_FRONT_PATH));
            addImage(intent.getStringExtra(EXTRA_BACK_PATH));
        }
        if (items.isEmpty()) {
            snack("Image load nahi hui");
        }

        ArrangeMath.reset(items);
        arrangeView.setContent(items, bitmaps);

        findViewById(R.id.btn_side_by_side).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ArrangeMath.autoLayout(items, false);
                arrangeView.notifyContentChanged();
            }
        });
        findViewById(R.id.btn_stack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ArrangeMath.autoLayout(items, true);
                arrangeView.notifyContentChanged();
            }
        });
        findViewById(R.id.btn_arrange_reset).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ArrangeMath.reset(items);
                arrangeView.notifyContentChanged();
            }
        });
        findViewById(R.id.btn_pdf).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onDownloadPdf();
            }
        });
        findViewById(R.id.btn_share).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onSharePdf();
            }
        });
    }

    private void addImage(String path) {
        if (path == null || path.isEmpty()) return;
        Bitmap bmp = ImageUtils.loadBitmap(path);
        if (bmp == null || bmp.getWidth() <= 0 || bmp.getHeight() <= 0) {
            if (bmp != null) bmp.recycle();
            return;
        }
        items.add(new PlacedImage(path, (float) bmp.getWidth() / (float) bmp.getHeight(), 50f));
        bitmaps.add(bmp);
    }

    private void onDownloadPdf() {
        try {
            byte[] pdf = exportPdf();
            savePdf("id-card.pdf", pdf);
        } catch (Exception e) {
            snack("PDF failed: " + e.getMessage());
        }
    }

    private void onSharePdf() {
        try {
            byte[] pdf = exportPdf();
            sharePdf("id-card.pdf", pdf);
        } catch (Exception e) {
            snack("PDF failed: " + e.getMessage());
        }
    }

    /** Builds the PDF fresh from the current arrangement/bitmap order. */
    private byte[] exportPdf() throws Exception {
        if (items.isEmpty()) throw new IllegalStateException("Koi image nahi hai");
        return ImagePdfWriter.buildPdf(items, bitmaps);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (arrangeView != null) {
            arrangeView.setContent(items, new ArrayList<Bitmap>());
        }
        for (Bitmap b : bitmaps) {
            if (b != null && !b.isRecycled()) b.recycle();
        }
        bitmaps.clear();
    }
}
