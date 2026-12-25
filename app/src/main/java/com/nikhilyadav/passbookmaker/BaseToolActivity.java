package com.nikhilyadav.passbookmaker;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import com.nikhilyadav.passbookmaker.util.FileNames;
import com.nikhilyadav.passbookmaker.util.PdfStore;

/**
 * Shared base for tool screens: binds the gradient toolbar, shows a snackbar,
 * and provides the common Download/Share PDF actions.
 */
public abstract class BaseToolActivity extends Activity {
    private TextView snackView;
    private Runnable snackHide;

    protected void bindToolbar(String title, String subtitle, String badge) {
        TextView titleView = findViewById(R.id.toolbar_title);
        if (titleView != null) titleView.setText(title == null ? "" : title);
        TextView subtitleView = findViewById(R.id.toolbar_subtitle);
        if (subtitleView != null) subtitleView.setText(subtitle == null ? "" : subtitle);
        TextView badgeView = findViewById(R.id.toolbar_badge);
        if (badgeView != null) {
            if (badge == null || badge.trim().isEmpty()) {
                badgeView.setVisibility(View.GONE);
            } else {
                badgeView.setVisibility(View.VISIBLE);
                badgeView.setText(badge);
            }
        }
        ImageButton back = findViewById(R.id.toolbar_back);
        if (back != null) {
            back.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    finish();
                }
            });
        }
    }

    protected void snack(String msg) {
        if (snackView == null) {
            ViewGroup content = (ViewGroup) findViewById(android.R.id.content);
            if (content == null) {
                toast(msg);
                return;
            }
            snackView = new TextView(this);
            int padH = dp(16);
            int padV = dp(10);
            snackView.setPadding(padH, padV, padH, padV);
            snackView.setBackgroundResource(R.drawable.bg_snackbar);
            snackView.setTextColor(0xFFFFFFFF);
            snackView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            snackView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            snackView.setGravity(Gravity.CENTER);
            snackView.setElevation(dp(8));
            snackView.setLineSpacing(dp(2), 1f);
            snackView.setClickable(false);
            snackView.setFocusable(false);

            int screenW = getResources().getDisplayMetrics().widthPixels;
            snackView.setMaxWidth(Math.max(dp(160), screenW - dp(40)));

            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            lp.bottomMargin = dp(96);
            lp.leftMargin = dp(20);
            lp.rightMargin = dp(20);
            content.addView(snackView, lp);

            snackHide = new Runnable() {
                @Override
                public void run() {
                    if (snackView != null) snackView.setVisibility(View.GONE);
                }
            };
        }
        snackView.removeCallbacks(snackHide);
        snackView.setText(msg == null ? "" : msg);
        snackView.setVisibility(View.VISIBLE);
        snackView.bringToFront();
        snackView.postDelayed(snackHide, 2200L);
    }

    protected void savePdf(String name, byte[] pdf) {
        String safe = FileNames.safePdfName(name, "bank-details.pdf");
        try {
            PdfStore.savePdfToDownloads(this, safe, pdf);
            snack("PDF saved: " + PdfStore.downloadsPathLabel(safe));
        } catch (Exception e) {
            snack("Save failed: " + e.getMessage());
        }
    }

    protected void sharePdf(String name, byte[] pdf) {
        String safe = FileNames.safePdfName(name, "bank-details.pdf");
        try {
            Uri uri = PdfStore.sharePdf(this, safe, pdf);
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("application/pdf");
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.putExtra(Intent.EXTRA_SUBJECT, safe);
            send.setClipData(ClipData.newUri(getContentResolver(), safe, uri));
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

            Intent chooser = Intent.createChooser(send, getString(R.string.share_pdf));
            chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(chooser);
        } catch (Exception e) {
            snack("Share failed: " + e.getMessage());
        }
    }

    protected void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
