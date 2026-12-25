package com.nikhilyadav.passbookmaker;

import com.nikhilyadav.passbookmaker.cash.CashCounterActivity;
import com.nikhilyadav.passbookmaker.idpdf.IdPdfActivity;
import com.nikhilyadav.passbookmaker.passbook.PassbookActivity;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Single place to register Home tools. Add a new Activity, an icon, and one
 * entry here; HomeActivity builds the grid solely from this list.
 */
public final class ToolRegistry {
    private static final List<ToolSpec> TOOLS = Collections.unmodifiableList(Arrays.asList(
            new ToolSpec(
                    "passbook",
                    "Passbook Maker",
                    "Bank account details se passbook-style A4 PDF banayein.",
                    R.drawable.ic_passbook,
                    R.color.primary,
                    PassbookActivity.class),
            new ToolSpec(
                    "idpdf",
                    "Image to A4 PDF",
                    "2 images crop karke A4 page par arrange karein.",
                    R.drawable.ic_idcard,
                    R.color.green,
                    IdPdfActivity.class),
            new ToolSpec(
                    "cash",
                    "Cash Counter",
                    "Cash counting, payment apps aur auto-save receipts.",
                    R.drawable.ic_cash_counter,
                    R.color.orange,
                    CashCounterActivity.class)
    ));

    private ToolRegistry() {
    }

    public static List<ToolSpec> tools() {
        return TOOLS;
    }
}
