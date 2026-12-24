package com.nikhilyadav.passbookmaker.passbook;

import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.nikhilyadav.passbookmaker.BaseToolActivity;
import com.nikhilyadav.passbookmaker.R;

/** Temporary shell; replaced with the full form and preview in the next task. */
public class PassbookActivity extends BaseToolActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getColor(R.color.bg));
        getLayoutInflater().inflate(R.layout.view_toolbar, root, true);
        TextView placeholder = new TextView(this);
        placeholder.setText("Passbook Maker");
        int pad = Math.round(24 * getResources().getDisplayMetrics().density);
        placeholder.setPadding(pad, pad, pad, pad);
        placeholder.setTextColor(getColor(R.color.text));
        root.addView(placeholder, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(root);
        bindToolbar("Passbook Maker", "Account details → A4 PDF", "A4");
    }
}
