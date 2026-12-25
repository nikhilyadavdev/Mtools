package com.nikhilyadav.passbookmaker.cash;

import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.nikhilyadav.passbookmaker.BaseToolActivity;
import com.nikhilyadav.passbookmaker.R;
import com.nikhilyadav.passbookmaker.util.UiDialogs;

import java.util.ArrayList;
import java.util.List;

/**
 * Cash Counter screen: fixed denomination rows with steppers, persistent
 * payment-app rows, live totals, debounced draft auto-save and Back-to-save
 * receipt commit.
 */
public class CashCounterActivity extends BaseToolActivity {
    private static final long SAVE_DELAY_MS = 350L;
    private static final long MAX_QTY = 999999L;
    private static final long MAX_PAYMENT = 999999999L;

    private static final class DenomRow {
        Denomination denomination;
        ImageView icon;
        TextView label;
        TextView kind;
        EditText qty;
        TextView amount;
        TextView minus;
        TextView plus;
    }

    private CashRepository repository;
    private CashStoreData data;
    private Handler handler;
    private Runnable saveRunnable;

    private LinearLayout denomList;
    private LinearLayout appsList;
    private View paymentEmpty;
    private TextView cashTotalView;
    private TextView cashPiecesView;
    private TextView grandTotalView;
    private TextView grandBreakdownView;

    private final List<DenomRow> denomRows = new ArrayList<DenomRow>();
    private boolean binding;
    private boolean firstResume = true;
    private boolean committed;
    private boolean saveErrorShown;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cash_counter);
        bindToolbar(getString(R.string.cash_title),
                getString(R.string.cash_subtitle),
                getString(R.string.cash_badge_live));

        denomList = findViewById(R.id.denom_list);
        appsList = findViewById(R.id.apps_list);
        paymentEmpty = findViewById(R.id.payment_empty);
        cashTotalView = findViewById(R.id.cash_total);
        cashPiecesView = findViewById(R.id.cash_pieces_meta);
        grandTotalView = findViewById(R.id.grand_total);
        grandBreakdownView = findViewById(R.id.grand_breakdown);

        repository = new CashRepository(this);
        handler = new Handler(Looper.getMainLooper());
        saveRunnable = new Runnable() {
            @Override
            public void run() {
                persistNow();
            }
        };

        decorateBackButton();
        buildDenominationRows();
        bindActions();
        loadAndPrune();
        bindDataToUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (firstResume) {
            firstResume = false;
            return;
        }
        // Returning from History/Receipt may have changed drafts or receipts
        // in storage; reload so this screen never overwrites newer state.
        handler.removeCallbacks(saveRunnable);
        loadAndPrune();
        bindDataToUi();
    }

    @Override
    protected void onPause() {
        super.onPause();
        flushSave();
    }

    @Override
    protected void onDestroy() {
        if (handler != null) handler.removeCallbacks(saveRunnable);
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        commitDraft();
        super.onBackPressed();
    }

    /**
     * Toolbar Back is a counting finish action. System/recents driven
     * finish() (e.g. CLEAR_TOP or task removal) must never commit: the draft
     * was already flushed on pause and reopens next launch.
     */
    private void decorateBackButton() {
        View back = findViewById(R.id.toolbar_back);
        if (back != null) {
            back.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    commitDraft();
                    finish();
                }
            });
        }
    }

    private void loadAndPrune() {
        data = repository.load();
        data.pruneForMonth(System.currentTimeMillis());
        repository.save(data);
    }

    private void bindActions() {
        View history = findViewById(R.id.btn_history);
        history.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                flushSave();
                startActivity(new Intent(CashCounterActivity.this, CashHistoryActivity.class));
            }
        });

        View addApp = findViewById(R.id.btn_add_app);
        addApp.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAddAppDialog();
            }
        });

        paymentEmpty.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAddAppDialog();
            }
        });
    }

    private void buildDenominationRows() {
        denomList.removeAllViews();
        denomRows.clear();
        LayoutInflater inflater = LayoutInflater.from(this);
        Denomination[] all = Denomination.values();

        for (int i = 0; i < all.length; i++) {
            final Denomination denom = all[i];
            View row = inflater.inflate(R.layout.item_cash_denomination, denomList, false);
            final DenomRow holder = new DenomRow();
            holder.denomination = denom;
            holder.icon = row.findViewById(R.id.denom_icon);
            holder.label = row.findViewById(R.id.denom_label);
            holder.kind = row.findViewById(R.id.denom_kind);
            holder.qty = row.findViewById(R.id.qty_input);
            holder.amount = row.findViewById(R.id.denom_amount);
            holder.minus = row.findViewById(R.id.btn_minus);
            holder.plus = row.findViewById(R.id.btn_plus);
            holder.qty.setText("0");

            holder.icon.setImageResource(CashUi.iconRes(denom));
            holder.label.setText(CashUi.denominationLabel(denom));
            holder.kind.setText(denom.isCoin() ? R.string.cash_denom_coin : R.string.cash_denom_note);
            holder.amount.setText(CashFormat.rupees(0));
            holder.minus.setContentDescription(
                    getString(R.string.cash_decrease) + " " + holder.label.getText());
            holder.plus.setContentDescription(
                    getString(R.string.cash_increase) + " " + holder.label.getText());

            View divider = row.findViewById(R.id.denom_divider);
            if (divider != null) {
                divider.setVisibility(i == all.length - 1 ? View.GONE : View.VISIBLE);
            }

            holder.minus.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    stepQuantity(holder, -1);
                }
            });
            holder.plus.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    stepQuantity(holder, 1);
                }
            });

            holder.qty.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                }

                @Override
                public void afterTextChanged(Editable s) {
                    if (binding || data == null) return;
                    long qty = parseClamped(s.toString(), MAX_QTY);
                    data.draft().setQuantity(holder.denomination, qty);
                    holder.amount.setText(CashFormat.rupees(qty * holder.denomination.rupees()));
                    updateTotals();
                    scheduleSave();
                }
            });

            holder.qty.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    if (!hasFocus && !binding) {
                        long qty = data.draft().quantity(holder.denomination);
                        setQtyText(holder.qty, String.valueOf(qty));
                    }
                }
            });

            holder.qty.setOnEditorActionListener(new TextView.OnEditorActionListener() {
                @Override
                public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent event) {
                    if (actionId == EditorInfo.IME_ACTION_DONE) {
                        v.clearFocus();
                        hideKeyboard(v);
                        return true;
                    }
                    return false;
                }
            });

            denomList.addView(row);
            denomRows.add(holder);
        }
    }

    private void bindDataToUi() {
        binding = true;
        try {
            for (DenomRow row : denomRows) {
                long qty = data.draft().quantity(row.denomination);
                if (!row.qty.getText().toString().equals(String.valueOf(qty))) {
                    row.qty.setText(String.valueOf(qty));
                }
                row.amount.setText(CashFormat.rupees(qty * row.denomination.rupees()));
            }
            rebuildPaymentRows();
            updateBadge();
        } finally {
            binding = false;
        }
        updateTotals();
    }

    private void rebuildPaymentRows() {
        boolean wasBinding = binding;
        binding = true;
        try {
            appsList.removeAllViews();
            List<String> apps = displayApps();
            boolean empty = apps.isEmpty();
            paymentEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
            appsList.setVisibility(empty ? View.GONE : View.VISIBLE);

            LayoutInflater inflater = LayoutInflater.from(this);
            for (final String appName : apps) {
                View row = inflater.inflate(R.layout.item_payment_app, appsList, false);
                TextView initial = row.findViewById(R.id.app_initial);
                TextView nameView = row.findViewById(R.id.app_name);
                final EditText amountField = row.findViewById(R.id.app_amount);
                ImageButton remove = row.findViewById(R.id.btn_remove_app);

                initial.setText(CashUi.initial(appName));
                nameView.setText(appName);
                long stored = data.draft().paymentAmount(appName);
                amountField.setText(stored > 0L ? String.valueOf(stored) : "");
                remove.setContentDescription(getString(R.string.cash_remove_app_desc, appName));

                remove.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        confirmRemoveApp(appName);
                    }
                });

                amountField.addTextChangedListener(new TextWatcher() {
                    @Override
                    public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                    }

                    @Override
                    public void onTextChanged(CharSequence s, int start, int before, int count) {
                    }

                    @Override
                    public void afterTextChanged(Editable s) {
                        if (binding || data == null) return;
                        long amount = parseClamped(s.toString(), MAX_PAYMENT);
                        data.draft().setPayment(appName, amount);
                        updateTotals();
                        scheduleSave();
                    }
                });

                amountField.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                    @Override
                    public void onFocusChange(View v, boolean hasFocus) {
                        if (!hasFocus && !binding) {
                            long storedNow = data.draft().paymentAmount(appName);
                            String want = storedNow > 0L ? String.valueOf(storedNow) : "";
                            if (!amountField.getText().toString().equals(want)) {
                                boolean prev = binding;
                                binding = true;
                                amountField.setText(want);
                                binding = prev;
                            }
                        }
                    }
                });

                amountField.setOnEditorActionListener(new TextView.OnEditorActionListener() {
                    @Override
                    public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent event) {
                        if (actionId == EditorInfo.IME_ACTION_DONE) {
                            v.clearFocus();
                            hideKeyboard(v);
                            return true;
                        }
                        return false;
                    }
                });

                appsList.addView(row);
            }
        } finally {
            binding = wasBinding;
        }
    }

    /** Saved apps in order, plus any extra payment names present in an edited draft. */
    private List<String> displayApps() {
        List<String> result = new ArrayList<String>(data.paymentApps());
        for (String key : data.draft().payments().keySet()) {
            if (!result.contains(key)) result.add(key);
        }
        return result;
    }

    private void stepQuantity(DenomRow holder, int delta) {
        long current = data.draft().quantity(holder.denomination);
        long next = Math.max(0L, Math.min(MAX_QTY, current + delta));
        data.draft().setQuantity(holder.denomination, next);
        setQtyText(holder.qty, String.valueOf(next));
        holder.amount.setText(CashFormat.rupees(next * holder.denomination.rupees()));
        updateTotals();
        scheduleSave();
    }

    private void setQtyText(EditText field, String text) {
        if (field.getText().toString().equals(text)) return;
        boolean prev = binding;
        binding = true;
        try {
            field.setText(text);
            field.setSelection(field.getText().length());
        } finally {
            binding = prev;
        }
    }

    private void updateBadge() {
        TextView badge = findViewById(R.id.toolbar_badge);
        if (badge == null) return;
        badge.setVisibility(View.VISIBLE);
        badge.setText(data.draftEditingId() != null
                ? R.string.cash_badge_edit
                : R.string.cash_badge_live);
    }

    private void updateTotals() {
        CashCount draft = data.draft();
        long cash = draft.cashTotal();
        long apps = draft.paymentTotal();
        long grand = draft.grandTotal();
        cashTotalView.setText(CashFormat.rupees(cash));
        cashPiecesView.setText(getString(R.string.cash_pieces_meta,
                CashFormat.number(draft.pieceCount())));
        grandTotalView.setText(CashFormat.rupees(grand));
        grandBreakdownView.setText(getString(R.string.cash_grand_breakdown,
                CashFormat.rupees(cash), CashFormat.rupees(apps)));
    }

    private void scheduleSave() {
        handler.removeCallbacks(saveRunnable);
        handler.postDelayed(saveRunnable, SAVE_DELAY_MS);
    }

    private boolean persistNow() {
        handler.removeCallbacks(saveRunnable);
        boolean ok = repository.save(data);
        if (ok) {
            saveErrorShown = false;
        } else if (!saveErrorShown) {
            saveErrorShown = true;
            snack(getString(R.string.cash_save_failed));
        }
        return ok;
    }

    private void flushSave() {
        if (data == null) return;
        handler.removeCallbacks(saveRunnable);
        if (repository.save(data)) {
            saveErrorShown = false;
        }
    }

    private void commitDraft() {
        if (committed || data == null) return;
        committed = true;
        handler.removeCallbacks(saveRunnable);

        String editingId = data.draftEditingId();
        boolean wasEditing = editingId != null;
        Receipt result = data.finishDraft(System.currentTimeMillis());
        boolean ok = repository.save(data);

        if (!ok) {
            toast(getString(R.string.cash_save_failed));
            return;
        }
        if (result != null) {
            toast(getString(wasEditing
                    ? R.string.cash_updated_toast
                    : R.string.cash_saved_toast));
        } else if (wasEditing) {
            toast(getString(R.string.cash_empty_edit_removed));
        }
    }

    private void showAddAppDialog() {
        final Dialog dialog = UiDialogs.createCard(this, R.layout.dialog_add_payment_app);
        final EditText input = dialog.findViewById(R.id.add_app_input);
        final TextView error = dialog.findViewById(R.id.add_app_error);
        View save = dialog.findViewById(R.id.btn_add_app_save);
        View cancel = dialog.findViewById(R.id.btn_add_app_cancel);

        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });

        final Runnable saveAction = new Runnable() {
            @Override
            public void run() {
                String name = CashStoreData.normalizeAppName(input.getText().toString());
                if (name.isEmpty()) {
                    showAddAppError(error, getString(R.string.cash_add_app_empty_error));
                    return;
                }
                if (name.length() > CashStoreData.MAX_APP_NAME_LENGTH) {
                    showAddAppError(error,
                            getString(R.string.cash_add_app_long_error, CashStoreData.MAX_APP_NAME_LENGTH));
                    return;
                }
                if (isSavedApp(name)) {
                    showAddAppError(error, getString(R.string.cash_add_app_duplicate_error));
                    return;
                }
                if (!data.addPaymentApp(name)) {
                    showAddAppError(error, getString(R.string.cash_add_app_duplicate_error));
                    return;
                }
                dialog.dismiss();
                rebuildPaymentRows();
                boolean ok = persistNow();
                if (ok) snack(getString(R.string.cash_add_app_saved, name));
            }
        };

        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveAction.run();
            }
        });
        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    saveAction.run();
                    return true;
                }
                return false;
            }
        });
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (error.getVisibility() == View.VISIBLE) error.setVisibility(View.GONE);
            }
        });
        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface d) {
                input.requestFocus();
                InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
            }
        });
        Window window = dialog.getWindow();
        if (window != null) {
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        UiDialogs.showCentered(this, dialog);
    }

    private void showAddAppError(TextView error, String message) {
        error.setText(message);
        error.setVisibility(View.VISIBLE);
    }

    private boolean isSavedApp(String name) {
        for (String existing : data.paymentApps()) {
            if (existing.equalsIgnoreCase(name)) return true;
        }
        return false;
    }

    private void confirmRemoveApp(final String appName) {
        final Dialog dialog = UiDialogs.createCard(this, R.layout.dialog_remove_payment_app);
        TextView message = dialog.findViewById(R.id.remove_app_message);
        View confirm = dialog.findViewById(R.id.btn_remove_app_confirm);
        View cancel = dialog.findViewById(R.id.btn_remove_app_cancel);

        message.setText(getString(R.string.cash_remove_app_message, appName));
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        confirm.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean removed = data.removePaymentApp(appName);
                if (!removed) {
                    // Draft-only (legacy) app name from an edited receipt.
                    data.draft().removePayment(appName);
                    removed = true;
                }
                dialog.dismiss();
                rebuildPaymentRows();
                updateTotals();
                boolean ok = persistNow();
                if (ok && removed) snack(getString(R.string.cash_remove_app_done, appName));
            }
        });
        UiDialogs.showCentered(this, dialog);
    }

    private static long parseClamped(String raw, long max) {
        if (raw == null) return 0L;
        String text = raw.trim();
        if (text.isEmpty()) return 0L;
        long value = 0L;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c < '0' || c > '9') continue;
            value = value * 10L + (c - '0');
            if (value >= max) return max;
        }
        return Math.max(0L, Math.min(value, max));
    }

    private void hideKeyboard(View view) {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
    }
}
