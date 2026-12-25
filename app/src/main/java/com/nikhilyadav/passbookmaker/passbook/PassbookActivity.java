package com.nikhilyadav.passbookmaker.passbook;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import com.nikhilyadav.passbookmaker.BaseToolActivity;
import com.nikhilyadav.passbookmaker.R;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Passbook Maker: bank detail form, live A4 preview, guides and stats. */
public class PassbookActivity extends BaseToolActivity {
    private static final String PREFS = "mtools_passbook";
    private static final String KEY_SHOW_BANK_LOGO = "show_bank_logo";

    private EditText fCif;
    private EditText fAcct;
    private EditText fIfsc;
    private EditText fHolder;
    private EditText fOcc;
    private EditText fAddr;
    private EditText fMicr;

    private TextView btnNomYes;
    private TextView btnNomNo;
    private TextView btnReset;
    private TextView btnPdf;
    private TextView btnShare;
    private View bankLogoRow;
    private Switch bankLogoToggle;

    private View tabDetails;
    private View tabPreview;
    private TextView tabDetailsLabel;
    private TextView tabPreviewLabel;
    private View tabDetailsTile;
    private View tabPreviewTile;
    private View tabDetailsIcon;
    private View tabPreviewIcon;
    private View panelDetails;
    private View panelPreview;
    private ScrollView scroll;

    private PassbookPreviewView preview;
    private TextView sizeBadge;
    private TextView statHeight;
    private TextView statHeightSub;
    private TextView statBottom;
    private TextView statBottomSub;
    private View statBottomCard;
    private TextView statRemaining;
    private TextView statRemainingSub;
    private TextView statFont;
    private TextView statFontSub;
    private TextView freeNote;

    private String nominee = "NO";
    private boolean showBankLogo;
    private PassbookLayout currentLayout;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_passbook);
        bindToolbar(getString(R.string.passbook_title),
                getString(R.string.passbook_subtitle),
                getString(R.string.passbook_badge));
        bindViews();
        attachInputBehavior();
        setupNominee();
        setupBankLogo();
        setupTabs();
        setupActions();
        applyDefaults();
        selectTab(false);
        render();
    }

    private void bindViews() {
        fCif = findViewById(R.id.f_cif);
        fAcct = findViewById(R.id.f_acct);
        fIfsc = findViewById(R.id.f_ifsc);
        fHolder = findViewById(R.id.f_holder);
        fOcc = findViewById(R.id.f_occ);
        fAddr = findViewById(R.id.f_addr);
        fMicr = findViewById(R.id.f_micr);

        btnNomYes = findViewById(R.id.btn_nom_yes);
        btnNomNo = findViewById(R.id.btn_nom_no);
        btnReset = findViewById(R.id.btn_reset);
        btnPdf = findViewById(R.id.btn_pdf);
        btnShare = findViewById(R.id.btn_share);
        bankLogoRow = findViewById(R.id.bank_logo_row);
        bankLogoToggle = findViewById(R.id.switch_bank_logo);

        tabDetails = findViewById(R.id.tab_details);
        tabPreview = findViewById(R.id.tab_preview);
        tabDetailsLabel = findViewById(R.id.tab_details_label);
        tabPreviewLabel = findViewById(R.id.tab_preview_label);
        tabDetailsTile = findViewById(R.id.tab_details_tile);
        tabPreviewTile = findViewById(R.id.tab_preview_tile);
        tabDetailsIcon = findViewById(R.id.tab_details_icon);
        tabPreviewIcon = findViewById(R.id.tab_preview_icon);
        panelDetails = findViewById(R.id.panel_details);
        panelPreview = findViewById(R.id.panel_preview);
        scroll = findViewById(R.id.passbook_scroll);

        preview = findViewById(R.id.passbook_preview);
        sizeBadge = findViewById(R.id.size_badge);
        statHeight = findViewById(R.id.stat_height);
        statHeightSub = findViewById(R.id.stat_height_sub);
        statBottom = findViewById(R.id.stat_bottom);
        statBottomSub = findViewById(R.id.stat_bottom_sub);
        statBottomCard = findViewById(R.id.stat_bottom_card);
        statRemaining = findViewById(R.id.stat_remaining);
        statRemainingSub = findViewById(R.id.stat_remaining_sub);
        statFont = findViewById(R.id.stat_font);
        statFontSub = findViewById(R.id.stat_font_sub);
        freeNote = findViewById(R.id.free_note);
    }

    private void attachInputBehavior() {
        attachInput(fCif);
        attachInput(fAcct);
        attachInput(fIfsc);
        attachInput(fHolder);
        attachInput(fOcc);
        attachInput(fAddr);
        attachInput(fMicr);
    }

    /** Live uppercase while preserving the cursor/selection, then re-render. */
    private void attachInput(final EditText field) {
        field.addTextChangedListener(new TextWatcher() {
            private boolean formatting;

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (formatting) return;
                String original = s.toString();
                String upper = original.toUpperCase(Locale.ROOT);
                if (!upper.equals(original)) {
                    formatting = true;
                    int selStart = field.getSelectionStart();
                    int selEnd = field.getSelectionEnd();
                    s.replace(0, s.length(), upper);
                    int len = s.length();
                    int a = selStart < 0 ? len : Math.min(selStart, len);
                    int b = selEnd < 0 ? len : Math.min(selEnd, len);
                    field.setSelection(Math.min(a, b), Math.max(a, b));
                    formatting = false;
                }
                render();
            }
        });
    }

    private void setupNominee() {
        btnNomYes.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                nominee = "YES";
                updateNomineeButtons();
                render();
            }
        });
        btnNomNo.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                nominee = "NO";
                updateNomineeButtons();
                render();
            }
        });
    }

    private void updateNomineeButtons() {
        boolean yes = "YES".equals(nominee);
        btnNomYes.setBackgroundResource(yes ? R.drawable.bg_seg_on : 0);
        btnNomYes.setTextColor(getColor(yes ? R.color.white : R.color.muted));
        btnNomNo.setBackgroundResource(yes ? 0 : R.drawable.bg_seg_on);
        btnNomNo.setTextColor(getColor(yes ? R.color.muted : R.color.white));
    }

    private void setupBankLogo() {
        showBankLogo = getSharedPreferences(PREFS, MODE_PRIVATE)
                .getBoolean(KEY_SHOW_BANK_LOGO, false);
        bankLogoToggle.setChecked(showBankLogo);
        bankLogoToggle.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (showBankLogo == isChecked) return;
                showBankLogo = isChecked;
                getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                        .putBoolean(KEY_SHOW_BANK_LOGO, isChecked).apply();
                render();
            }
        });
        bankLogoRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                bankLogoToggle.toggle();
            }
        });
    }

    private void setupTabs() {
        tabDetails.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectTab(false);
            }
        });
        tabPreview.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectTab(true);
            }
        });
    }

    private void setupActions() {
        btnReset.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                applyDefaults();
                updateNomineeButtons();
                render();
                snack("Default details restore ho gayi");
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
    }

    private void selectTab(boolean previewTab) {
        panelDetails.setVisibility(previewTab ? View.GONE : View.VISIBLE);
        panelPreview.setVisibility(previewTab ? View.VISIBLE : View.GONE);
        styleTab(tabDetailsLabel, tabDetailsTile, tabDetailsIcon, !previewTab);
        styleTab(tabPreviewLabel, tabPreviewTile, tabPreviewIcon, previewTab);
        scroll.scrollTo(0, 0);
        if (previewTab) render();
    }

    private void styleTab(TextView label, View tile, View icon, boolean active) {
        int color = getColor(active ? R.color.primary : R.color.muted);
        tile.setBackgroundResource(active ? R.drawable.bg_nav_active : 0);
        if (icon instanceof android.widget.ImageView) {
            ((android.widget.ImageView) icon).setColorFilter(color);
        }
        label.setTextColor(color);
        label.setTypeface(null, active ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
    }

    private void applyDefaults() {
        Map<String, String> defaults = PassbookFormModel.defaultValues();
        fCif.setText(defaults.get("cif"));
        fAcct.setText(defaults.get("acct"));
        fIfsc.setText(defaults.get("ifsc"));
        fHolder.setText(defaults.get("holder"));
        fOcc.setText(defaults.get("occ"));
        fAddr.setText(defaults.get("addr"));
        fMicr.setText(defaults.get("micr"));
        nominee = defaults.get("nom");
        updateNomineeButtons();
    }

    private Map<String, String> readValues() {
        LinkedHashMap<String, String> values = new LinkedHashMap<String, String>();
        values.put("cif", PassbookFormModel.normalize(fCif.getText().toString()));
        values.put("acct", PassbookFormModel.normalize(fAcct.getText().toString()));
        values.put("ifsc", PassbookFormModel.normalize(fIfsc.getText().toString()));
        values.put("holder", PassbookFormModel.normalize(fHolder.getText().toString()));
        values.put("occ", PassbookFormModel.normalize(fOcc.getText().toString()));
        values.put("addr", PassbookFormModel.normalize(fAddr.getText().toString()));
        values.put("nom", PassbookFormModel.normalize(nominee));
        values.put("micr", PassbookFormModel.normalize(fMicr.getText().toString()));
        return values;
    }

    private void render() {
        PassbookLayout layout = PassbookLayoutEngine.compute(readValues());
        currentLayout = layout;
        if (preview == null) return;
        preview.setShowWatermark(showBankLogo);
        preview.setLayout(layout);

        boolean autoFit = layout.fontSizePt < PassbookLayoutEngine.BASE_SIZE;
        sizeBadge.setText(autoFit
                ? fmtPt(layout.fontSizePt) + " pt · auto-fit"
                : fmtPt(layout.fontSizePt) + " pt");

        statHeight.setText(fmtCm(layout.textHeightMm) + " cm");

        statBottom.setText(fmtCm(layout.textBottomMm) + " cm");
        if (layout.insideLimit) {
            statBottom.setTextColor(getColor(R.color.green));
            statBottomSub.setTextColor(getColor(R.color.green));
            statBottomSub.setText(R.string.stat_bottom_ok);
            statBottomCard.setBackgroundResource(R.drawable.bg_stat_ok);
        } else {
            statBottom.setTextColor(getColor(R.color.red));
            statBottomSub.setTextColor(getColor(R.color.red));
            statBottomSub.setText(R.string.stat_bottom_out);
            statBottomCard.setBackgroundResource(R.drawable.bg_stat_warn);
        }

        statRemaining.setText(fmtCm(Math.max(0f, PassbookLayoutEngine.LIMIT_FROM_TOP - layout.textBottomMm)) + " cm");

        statFont.setText(fmtPt(layout.fontSizePt) + " pt");
        statFontSub.setText(autoFit ? R.string.stat_font_auto_sub : R.string.stat_font_max_sub);

        freeNote.setText("Neeche bacha space (bottom margin tak): " + fmtCm(layout.freeHeightMm) + " cm");
    }

    private void onDownloadPdf() {
        try {
            byte[] pdf = exportPdf();
            savePdf("bank-details.pdf", pdf);
        } catch (Exception e) {
            snack("PDF failed: " + e.getMessage());
        }
    }

    private void onSharePdf() {
        try {
            byte[] pdf = exportPdf();
            sharePdf("bank-details.pdf", pdf);
        } catch (Exception e) {
            snack("PDF failed: " + e.getMessage());
        }
    }

    /** Computes the current layout and renders it into PDF bytes. */
    private byte[] exportPdf() throws Exception {
        PassbookLayout layout = PassbookLayoutEngine.compute(readValues());
        currentLayout = layout;
        android.graphics.Bitmap watermark = showBankLogo
                ? PassbookPageRenderer.loadWatermark(this) : null;
        android.graphics.Typeface mono = PassbookPageRenderer.loadTypeface(this);
        return PassbookPdfWriter.buildPdf(layout, watermark, mono);
    }

    private static String fmtPt(float pt) {
        if (Math.abs(pt - Math.round(pt)) < 0.01f) return String.valueOf(Math.round(pt));
        return String.format(Locale.US, "%.1f", pt);
    }

    private static String fmtCm(float mm) {
        return String.format(Locale.US, "%.1f", mm / 10f);
    }
}
