package com.nikhilyadav.passbookmaker.cash;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.nikhilyadav.passbookmaker.BaseToolActivity;
import com.nikhilyadav.passbookmaker.R;

import java.util.Map;

/**
 * Receipt-paper detail for one saved receipt with non-zero cash/app lines,
 * totals, edited timestamp and Edit action into Cash Counter.
 */
public class ReceiptActivity extends BaseToolActivity {
    public static final String EXTRA_RECEIPT_ID = "receipt_id";

    private CashRepository repository;
    private CashStoreData data;
    private String receiptId;

    private TextView receiptNumber;
    private TextView receiptDateTime;
    private TextView cashTotal;
    private TextView appsTotal;
    private TextView grandTotal;
    private TextView editedNote;
    private LinearLayout cashLines;
    private LinearLayout appLines;
    private View cashSection;
    private View appsSection;
    private View editButton;
    private boolean leaving;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_receipt);
        bindToolbar(getString(R.string.receipt_title),
                getString(R.string.receipt_subtitle),
                getString(R.string.receipt_badge));

        receiptId = getIntent().getStringExtra(EXTRA_RECEIPT_ID);
        receiptNumber = findViewById(R.id.receipt_number);
        receiptDateTime = findViewById(R.id.receipt_datetime);
        cashTotal = findViewById(R.id.receipt_cash_total);
        appsTotal = findViewById(R.id.receipt_apps_total);
        grandTotal = findViewById(R.id.receipt_grand_total);
        editedNote = findViewById(R.id.receipt_edited_note);
        cashLines = findViewById(R.id.cash_lines);
        appLines = findViewById(R.id.app_lines);
        cashSection = findViewById(R.id.cash_section);
        appsSection = findViewById(R.id.apps_section);
        editButton = findViewById(R.id.btn_edit_receipt);

        repository = new CashRepository(this);
        editButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                beginEdit();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        if (leaving) return;
        long now = System.currentTimeMillis();
        data = repository.load();
        data.pruneForMonth(now);
        repository.save(data);

        Receipt receipt = receiptId == null ? null : data.findReceipt(receiptId);
        if (receipt == null) {
            leaving = true;
            toast(getString(R.string.receipt_missing));
            finish();
            return;
        }
        render(receipt);
    }

    private void render(Receipt receipt) {
        CashCount count = receipt.count();
        receiptNumber.setText(getString(R.string.receipt_number_value, receipt.number()));
        receiptDateTime.setText(CashFormat.dateTime(receipt.createdAt()));

        LayoutInflater inflater = LayoutInflater.from(this);
        cashLines.removeAllViews();
        boolean hasCash = false;
        for (Denomination denomination : Denomination.values()) {
            long qty = count.quantity(denomination);
            if (qty <= 0L) continue;
            hasCash = true;
            View row = inflater.inflate(R.layout.item_receipt_line, cashLines, false);
            ImageView icon = row.findViewById(R.id.line_icon);
            icon.setVisibility(View.VISIBLE);
            icon.setImageResource(CashUi.iconRes(denomination));
            TextView label = row.findViewById(R.id.line_label);
            label.setText(getString(R.string.receipt_line_denom,
                    CashUi.denominationLabel(denomination), CashFormat.number(qty)));
            TextView amount = row.findViewById(R.id.line_amount);
            amount.setText(CashFormat.rupees(qty * denomination.rupees()));
            cashLines.addView(row);
        }
        cashSection.setVisibility(hasCash ? View.VISIBLE : View.GONE);
        cashLines.setVisibility(hasCash ? View.VISIBLE : View.GONE);

        appLines.removeAllViews();
        boolean hasApps = false;
        for (Map.Entry<String, Long> entry : count.payments().entrySet()) {
            Long value = entry.getValue();
            long amountValue = value == null ? 0L : value;
            if (amountValue <= 0L) continue;
            hasApps = true;
            View row = inflater.inflate(R.layout.item_receipt_line, appLines, false);
            ImageView icon = row.findViewById(R.id.line_icon);
            icon.setVisibility(View.GONE);
            TextView label = row.findViewById(R.id.line_label);
            label.setText(entry.getKey());
            TextView amount = row.findViewById(R.id.line_amount);
            amount.setText(CashFormat.rupees(amountValue));
            appLines.addView(row);
        }
        appsSection.setVisibility(hasApps ? View.VISIBLE : View.GONE);
        appLines.setVisibility(hasApps ? View.VISIBLE : View.GONE);

        cashTotal.setText(CashFormat.rupees(count.cashTotal()));
        appsTotal.setText(CashFormat.rupees(count.paymentTotal()));
        grandTotal.setText(CashFormat.rupees(count.grandTotal()));

        if (receipt.isEdited()) {
            editedNote.setVisibility(View.VISIBLE);
            editedNote.setText(getString(R.string.receipt_edited_note,
                    CashFormat.dateTime(receipt.updatedAt())));
        } else {
            editedNote.setVisibility(View.GONE);
        }
        editButton.setVisibility(View.VISIBLE);
    }

    /**
     * Loads this receipt into Cash Counter for editing. If another draft is
     * active, beginEdit finalizes it first so no entered count is lost.
     */
    private void beginEdit() {
        if (receiptId == null) return;
        long now = System.currentTimeMillis();
        data = repository.load();
        data.pruneForMonth(now);
        boolean hadOtherDraft = (data.draftEditingId() != null
                && !receiptId.equals(data.draftEditingId()))
                || (data.draftEditingId() == null && !data.draft().isEmpty());
        boolean ok = data.beginEdit(receiptId, now);
        repository.save(data);
        if (!ok) {
            refresh();
            return;
        }
        if (hadOtherDraft) toast(getString(R.string.cash_prev_draft_saved));
        startActivity(new Intent(this, CashCounterActivity.class));
    }
}
