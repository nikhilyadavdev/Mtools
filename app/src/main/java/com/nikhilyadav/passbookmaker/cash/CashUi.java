package com.nikhilyadav.passbookmaker.cash;

import com.nikhilyadav.passbookmaker.R;

import java.util.Locale;

/** Small UI-only helpers shared by Cash Counter screens. */
public final class CashUi {
    private CashUi() {
    }

    public static int iconRes(Denomination denomination) {
        if (denomination == null) return R.drawable.ic_note_500;
        switch (denomination) {
            case NOTE_500:
                return R.drawable.ic_note_500;
            case NOTE_200:
                return R.drawable.ic_note_200;
            case NOTE_100:
                return R.drawable.ic_note_100;
            case NOTE_50:
                return R.drawable.ic_note_50;
            case NOTE_20:
                return R.drawable.ic_note_20;
            case NOTE_10:
                return R.drawable.ic_note_10;
            case NOTE_5:
                return R.drawable.ic_note_5;
            case COIN_2:
                return R.drawable.ic_coin_2;
            case COIN_1:
            default:
                return R.drawable.ic_coin_1;
        }
    }

    public static String denominationLabel(Denomination denomination) {
        return denomination == null ? "" : CashFormat.rupees(denomination.rupees());
    }

    public static String initial(String name) {
        if (name == null) return "?";
        String trimmed = name.trim();
        if (trimmed.isEmpty()) return "?";
        return trimmed.substring(0, 1).toUpperCase(Locale.ENGLISH);
    }
}
