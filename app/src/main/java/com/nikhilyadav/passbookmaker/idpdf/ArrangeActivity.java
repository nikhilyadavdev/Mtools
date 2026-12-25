package com.nikhilyadav.passbookmaker.idpdf;

import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.nikhilyadav.passbookmaker.BaseToolActivity;
import com.nikhilyadav.passbookmaker.R;

import java.util.ArrayList;
import java.util.List;

/** Arrange one or two cropped images on an A4 page and export the PDF. */
public class ArrangeActivity extends BaseToolActivity {
    public static final String EXTRA_FRONT_PATH = "front_path";
    public static final String EXTRA_BACK_PATH = "back_path";

    private static final int STYLE_COLOUR = 0;
    private static final int STYLE_SCAN = 1;

    private final List<PlacedImage> items = new ArrayList<PlacedImage>();
    private final List<Bitmap> bitmaps = new ArrayList<Bitmap>();
    private final List<Bitmap> scanBitmaps = new ArrayList<Bitmap>();

    private ArrangeView arrangeView;
    private TextView btnStyleColour;
    private TextView btnStyleScan;
    private TextView btnPdf;
    private TextView btnShare;
    private View scanProgress;

    private int printStyle = STYLE_SCAN;
    private boolean scanReady;
    private boolean scanning;
    private boolean destroyed;
    private int scanGeneration;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_arrange);
        bindToolbar(getString(R.string.arrange_title),
                getString(R.string.arrange_subtitle),
                getString(R.string.arrange_badge));

        arrangeView = findViewById(R.id.arrange_view);
        btnStyleColour = findViewById(R.id.btn_style_colour);
        btnStyleScan = findViewById(R.id.btn_style_scan);
        btnPdf = findViewById(R.id.btn_pdf);
        btnShare = findViewById(R.id.btn_share);
        scanProgress = findViewById(R.id.scan_progress);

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

        btnStyleColour.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectStyle(STYLE_COLOUR);
            }
        });
        btnStyleScan.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectStyle(STYLE_SCAN);
            }
        });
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
        btnPdf.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onDownloadPdf();
            }
        });
        btnShare.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onSharePdf();
            }
        });

        updateStyleUi();
        updateActionState();
        startScanIfNeeded();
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

    private void selectStyle(int style) {
        if (style == printStyle) return;
        printStyle = style;
        updateStyleUi();
        if (style == STYLE_COLOUR) {
            arrangeView.setBitmaps(bitmaps);
        } else if (scanReady) {
            arrangeView.setBitmaps(scanBitmaps);
        } else {
            arrangeView.setBitmaps(bitmaps);
            startScanIfNeeded();
        }
        updateActionState();
    }

    private void updateStyleUi() {
        boolean scan = printStyle == STYLE_SCAN;
        btnStyleColour.setBackgroundResource(scan ? 0 : R.drawable.bg_seg_on);
        btnStyleColour.setTextColor(getColor(scan ? R.color.muted : R.color.white));
        btnStyleScan.setBackgroundResource(scan ? R.drawable.bg_seg_on : 0);
        btnStyleScan.setTextColor(getColor(scan ? R.color.white : R.color.muted));
    }

    private void updateActionState() {
        boolean busy = scanning && printStyle == STYLE_SCAN;
        if (scanProgress != null) {
            scanProgress.setVisibility(busy ? View.VISIBLE : View.GONE);
        }
        setActionEnabled(btnPdf, !busy);
        setActionEnabled(btnShare, !busy);
    }

    private static void setActionEnabled(TextView view, boolean enabled) {
        if (view == null) return;
        view.setEnabled(enabled);
        view.setAlpha(enabled ? 1f : 0.5f);
    }

    private void startScanIfNeeded() {
        if (scanReady || scanning || items.isEmpty()) {
            if (scanReady && printStyle == STYLE_SCAN) arrangeView.setBitmaps(scanBitmaps);
            updateActionState();
            return;
        }

        scanning = true;
        final int generation = ++scanGeneration;
        final List<String> paths = new ArrayList<String>();
        for (int i = 0; i < items.size(); i++) {
            paths.add(items.get(i).path);
        }
        updateActionState();

        Thread worker = new Thread(new Runnable() {
            @Override
            public void run() {
                List<Bitmap> result = new ArrayList<Bitmap>();
                boolean failed = false;
                for (int i = 0; i < paths.size(); i++) {
                    Bitmap original = null;
                    try {
                        original = ImageUtils.loadBitmap(paths.get(i));
                        if (original == null) {
                            failed = true;
                            break;
                        }
                        Bitmap scan = ScanProcessor.grayscaleScan(original);
                        if (scan == null) {
                            failed = true;
                            break;
                        }
                        result.add(scan);
                    } catch (Throwable ignored) {
                        failed = true;
                        break;
                    } finally {
                        if (original != null && !original.isRecycled()) original.recycle();
                    }
                }

                final List<Bitmap> finalResult = failed ? null : result;
                if (failed) recycleAll(result);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (destroyed || generation != scanGeneration) {
                            recycleAll(finalResult);
                            return;
                        }
                        scanning = false;
                        if (finalResult == null || finalResult.size() != paths.size()) {
                            recycleAll(finalResult);
                            printStyle = STYLE_COLOUR;
                            updateStyleUi();
                            arrangeView.setBitmaps(bitmaps);
                            snack(getString(R.string.arrange_scan_failed));
                        } else {
                            recycleAll(scanBitmaps);
                            scanBitmaps.addAll(finalResult);
                            scanReady = true;
                            if (printStyle == STYLE_SCAN) arrangeView.setBitmaps(scanBitmaps);
                        }
                        updateActionState();
                    }
                });
            }
        }, "scan-filter");
        worker.start();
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
        if (printStyle == STYLE_SCAN) {
            if (scanning || !scanReady) {
                throw new IllegalStateException("Scan processing chal rahi hai");
            }
            return ImagePdfWriter.buildPdf(items, scanBitmaps);
        }
        return ImagePdfWriter.buildPdf(items, bitmaps);
    }

    private static void recycleAll(List<Bitmap> list) {
        if (list == null) return;
        for (Bitmap b : list) {
            if (b != null && !b.isRecycled()) {
                try {
                    b.recycle();
                } catch (Exception ignored) {
                }
            }
        }
        list.clear();
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        scanGeneration++;
        if (arrangeView != null) {
            arrangeView.setContent(items, new ArrayList<Bitmap>());
        }
        recycleAll(bitmaps);
        recycleAll(scanBitmaps);
        scanReady = false;
        super.onDestroy();
    }
}
