package com.nikhilyadav.passbookmaker.passbook;

import java.util.LinkedHashMap;

/** Defaults and normalization rules for the Passbook Maker form. */
public final class PassbookFormModel {
    private PassbookFormModel() {
    }

    /** Keys follow the visual/PDF field order. */
    public static LinkedHashMap<String, String> defaultValues() {
        LinkedHashMap<String, String> values = new LinkedHashMap<String, String>();
        values.put("cif", "");
        values.put("acct", "");
        values.put("ifsc", "BARB0BUPGBX");
        values.put("holder", "");
        values.put("occ", "");
        values.put("addr", "");
        values.put("nom", "NO");
        values.put("micr", "273454062");
        return values;
    }

    /** Trim, collapse all whitespace runs to one space, and uppercase. */
    public static String normalize(String raw) {
        if (raw == null) return "";
        return raw.replaceAll("[\\s\\u00A0]+", " ").trim().toUpperCase(java.util.Locale.ROOT);
    }
}
