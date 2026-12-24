package com.nikhilyadav.passbookmaker.idpdf;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/** Temporary stub; replaced with the real crop UI in Task 6. */
public class CropActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent in = getIntent();
        String source = in == null ? null : in.getStringExtra(IdPdfActivity.EXTRA_SOURCE_PATH);
        int slot = in == null ? 0 : in.getIntExtra(IdPdfActivity.EXTRA_SLOT, 0);
        Intent out = new Intent();
        out.putExtra(IdPdfActivity.EXTRA_CROPPED_PATH, source);
        out.putExtra(IdPdfActivity.EXTRA_SLOT, slot);
        setResult(RESULT_OK, out);
        finish();
    }
}
