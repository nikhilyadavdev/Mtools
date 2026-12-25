package com.nikhilyadav.passbookmaker.cash;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.nikhilyadav.passbookmaker.BaseToolActivity;
import com.nikhilyadav.passbookmaker.R;

import java.util.List;

/**
 * Calendar-month receipt history, newest first, with summary totals and a
 * clean empty state. Older-month receipts are pruned on every load.
 */
public class CashHistoryActivity extends BaseToolActivity {
    private CashRepository repository;
    private CashStoreData data;

    private TextView monthLabel;
    private TextView monthTotal;
    private TextView monthMeta;
    private View receiptsHeader;
    private LinearLayout receiptsList;
    private View emptyView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cash_history);
        bindToolbar(getString(R.string.cash_history_title),
                getString(R.string.cash_history_subtitle),
                null);

        monthLabel = findViewById(R.id.history_month_label);
        monthTotal = findViewById(R.id.history_month_total);
        monthMeta = findViewById(R.id.history_month_meta);
        receiptsHeader = findViewById(R.id.receipts_header);
        receiptsList = findViewById(R.id.receipts_list);
        emptyView = findViewById(R.id.history_empty);

        repository = new CashRepository(this);
        View openCounter = findViewById(R.id.btn_open_counter);
        openCounter.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(CashHistoryActivity.this, CashCounterActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(intent);
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        long now = System.currentTimeMillis();
        data = repository.load();
        data.pruneForMonth(now);
        repository.save(data);

        bindToolbar(getString(R.string.cash_history_title),
                getString(R.string.cash_history_subtitle),
                CashFormat.monthBadge(now));

        List<Receipt> receipts = data.receipts();
        long cash = 0L;
        long apps = 0L;
        for (Receipt receipt : receipts) {
            CashCount count = receipt.count();
            cash += count.cashTotal();
            apps += count.paymentTotal();
        }

        monthLabel.setText(CashFormat.monthLabel(now));
        monthTotal.setText(CashFormat.rupees(cash + apps));
        monthMeta.setText(getString(R.string.cash_history_meta,
                CashFormat.number(receipts.size()),
                CashFormat.rupees(cash),
                CashFormat.rupees(apps)));

        receiptsList.removeAllViews();
        boolean empty = receipts.isEmpty();
        receiptsHeader.setVisibility(empty ? View.GONE : View.VISIBLE);
        receiptsList.setVisibility(empty ? View.GONE : View.VISIBLE);
        emptyView.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) return;

        LayoutInflater inflater = LayoutInflater.from(this);
        for (final Receipt receipt : receipts) {
            View card = inflater.inflate(R.layout.item_receipt_card, receiptsList, false);
            final CashCount count = receipt.count();
            String title = getString(R.string.receipt_card_title, receipt.number());
            String dateText = CashFormat.dateTime(receipt.createdAt());
            if (receipt.isEdited()) {
                dateText = dateText + " · " + getString(R.string.receipt_card_edited);
            }
            String totalText = CashFormat.rupees(count.grandTotal());

            TextView titleView = card.findViewById(R.id.card_receipt_title);
            TextView dateView = card.findViewById(R.id.card_receipt_date);
            TextView totalView = card.findViewById(R.id.card_receipt_total);
            TextView cashChip = card.findViewById(R.id.card_cash_chip);
            TextView appsChip = card.findViewById(R.id.card_apps_chip);

            titleView.setText(title);
            dateView.setText(dateText);
            totalView.setText(totalText);
            cashChip.setText(getString(R.string.cash_history_cash_chip,
                    CashFormat.rupees(count.cashTotal())));
            appsChip.setText(getString(R.string.cash_history_apps_chip,
                    CashFormat.rupees(count.paymentTotal())));
            card.setContentDescription(title + ", " + dateText + ", " + totalText);

            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent intent = new Intent(CashHistoryActivity.this, ReceiptActivity.class);
                    intent.putExtra(ReceiptActivity.EXTRA_RECEIPT_ID, receipt.id());
                    startActivity(intent);
                }
            });
            receiptsList.addView(card);
        }
    }
}
