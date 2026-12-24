package com.nikhilyadav.passbookmaker.idpdf;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import com.nikhilyadav.passbookmaker.R;

/** Crop screen: drag/resize crop rectangle, rotate, reset and return cropped PNG. */
public class CropActivity extends Activity {
    private CropView cropView;
    private int slot;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent in = getIntent();
        String sourcePath = in == null ? null : in.getStringExtra(IdPdfActivity.EXTRA_SOURCE_PATH);
        slot = in == null ? 0 : in.getIntExtra(IdPdfActivity.EXTRA_SLOT, 0);
        if (slot < 0 || slot > 1) slot = 0;

        setContentView(R.layout.activity_crop);
        bindToolbar();

        cropView = findViewById(R.id.crop_view);
        Bitmap source = sourcePath == null ? null : ImageUtils.loadBitmap(sourcePath);
        if (source == null) {
            Toast.makeText(this, "Image load nahi hui", Toast.LENGTH_LONG).show();
            setResult(RESULT_CANCELED);
            finish();
            return;
        }
        cropView.setBitmap(source);

        findViewById(R.id.btn_cancel).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cancelCrop();
            }
        });
        findViewById(R.id.btn_rotate).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cropView.rotateClockwise();
            }
        });
        findViewById(R.id.btn_reset_crop).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cropView.resetCrop();
            }
        });
        findViewById(R.id.btn_crop_done).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finishCrop();
            }
        });
    }

    private void bindToolbar() {
        ImageButton back = findViewById(R.id.toolbar_back);
        if (back != null) {
            back.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    cancelCrop();
                }
            });
        }
        TextView title = findViewById(R.id.toolbar_title);
        if (title != null) title.setText(R.string.crop_title);
        TextView subtitle = findViewById(R.id.toolbar_subtitle);
        if (subtitle != null) subtitle.setText(R.string.crop_subtitle);
        TextView badge = findViewById(R.id.toolbar_badge);
        if (badge != null) {
            badge.setVisibility(View.VISIBLE);
            badge.setText((slot + 1) + " / 2");
        }
    }

    private void cancelCrop() {
        setResult(RESULT_CANCELED);
        finish();
    }

    private void finishCrop() {
        try {
            Bitmap src = cropView == null ? null : cropView.getBitmap();
            if (src == null || src.isRecycled()) {
                throw new IllegalStateException("No image");
            }
            Bitmap cropped = ImageUtils.crop(src, cropView.getCropRect());
            String path;
            try {
                path = ImageUtils.saveTempPng(this, cropped, "crop" + (slot + 1));
            } finally {
                if (cropped != null && !cropped.isRecycled()) cropped.recycle();
            }
            if (path == null || path.isEmpty()) throw new IllegalStateException("Save failed");
            Intent out = new Intent();
            out.putExtra(IdPdfActivity.EXTRA_CROPPED_PATH, path);
            out.putExtra(IdPdfActivity.EXTRA_SLOT, slot);
            setResult(RESULT_OK, out);
            finish();
        } catch (Exception e) {
            Toast.makeText(this, "Crop failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
            setResult(RESULT_CANCELED);
            finish();
        }
    }

    @Override
    public void onBackPressed() {
        cancelCrop();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (cropView != null) {
            Bitmap b = cropView.getBitmap();
            if (b != null && !b.isRecycled()) b.recycle();
            cropView.setBitmap(null);
        }
    }
}
