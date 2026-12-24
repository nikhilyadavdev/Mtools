package com.nikhilyadav.passbookmaker.passbook;

import com.nikhilyadav.passbookmaker.util.A4;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Exact Java port of the Passbook Maker layout rules: 13 pt max, 0.5 pt
 * shrink steps down to 6 pt, and a text block that stays inside the 8.5 cm band.
 */
public final class PassbookLayoutEngine {
    public static final float PAGE_W = 210f;
    public static final float PAGE_H = 297f;
    public static final float LIMIT_FROM_TOP = 85f;
    public static final float TOP = 15f;
    public static final float RIGHT = 15f;
    public static final float LEFT = 55f;
    public static final float BOTTOM = 15f;
    public static final float BASE_SIZE = 13f;
    public static final float MIN_SIZE = 6f;
    public static final float LINE_HEIGHT = 1.35f;
    public static final int LABEL_WIDTH = 14;
    public static final String GAP = " : ";
    public static final String INDENT = repeat(" ", LABEL_WIDTH + 3);

    private static final String[] KEYS = {
            "cif", "acct", "ifsc", "holder", "occ", "addr", "nom", "micr"
    };
    private static final String[] LABELS = {
            "CIF NUMBER", "ACCOUNT NUMBER", "IFSC", "A/C HOLDER",
            "OCCUPATION", "COMM ADDRESS", "NOMINEE ADDED", "MICR CODE"
    };

    private PassbookLayoutEngine() {
    }

    public static PassbookLayout compute(Map<String, String> values) {
        Map<String, String> normalized = new HashMap<String, String>();
        for (String key : KEYS) {
            String raw = values == null ? null : values.get(key);
            normalized.put(key, PassbookFormModel.normalize(raw));
        }

        double availW = Math.max(20d, PAGE_W - LEFT - RIGHT);
        double limit = LIMIT_FROM_TOP - TOP;
        float size = BASE_SIZE;
        List<String> rows;
        double charW;
        int valueChars;
        double h;
        int maxRowLen;

        while (true) {
            charW = 0.6d * size * A4.MM_PER_PT;
            int maxChars = (int) Math.floor(availW / charW);
            valueChars = Math.max(6, maxChars - (LABEL_WIDTH + GAP.length()));
            rows = buildRows(normalized, valueChars);
            maxRowLen = 1;
            for (String row : rows) {
                if (row.length() > maxRowLen) maxRowLen = row.length();
            }
            h = rows.size() * LINE_HEIGHT * size * A4.MM_PER_PT;
            boolean fits = (h <= limit) && (maxRowLen * charW <= availW + 0.01d);
            if (fits || size <= MIN_SIZE) break;
            size = Math.max(MIN_SIZE, Math.round((size - 0.5f) * 10f) / 10f);
        }

        float lineHeightMm = (float) (LINE_HEIGHT * size * A4.MM_PER_PT);
        float textHeightMm = (float) h;
        float textBottomMm = TOP + textHeightMm;
        boolean insideLimit = (TOP + h) <= LIMIT_FROM_TOP + 0.001d;
        float freeHeightMm = (float) (PAGE_H - TOP - h - BOTTOM);
        float usedWidthMm = (float) (maxRowLen * charW);
        float rightEdgeMm = PAGE_W - RIGHT;
        return new PassbookLayout(rows, size, lineHeightMm, textHeightMm, textBottomMm,
                usedWidthMm, freeHeightMm, rightEdgeMm, insideLimit);
    }

    public static List<String> wrapWords(String text, int width) {
        String s = text == null ? "" : text.trim();
        if (s.isEmpty()) return Collections.singletonList("");
        String[] words = s.split("\\s+");
        List<String> lines = new ArrayList<String>();
        String cur = "";
        for (String w : words) {
            if (w.isEmpty()) continue;
            if (cur.isEmpty()) {
                cur = w;
            } else if (cur.length() + 1 + w.length() <= width) {
                cur += " " + w;
            } else {
                lines.add(cur);
                cur = w;
            }
        }
        if (cur.isEmpty() && lines.isEmpty()) return Collections.singletonList("");
        lines.add(cur);
        return lines;
    }

    public static List<String> buildRows(Map<String, String> values, int valueChars) {
        List<String> rows = new ArrayList<String>();
        for (int f = 0; f < KEYS.length; f++) {
            String value = values == null ? null : values.get(KEYS[f]);
            if (value == null) value = "";
            String label = LABELS[f] + repeat(" ", Math.max(0, LABEL_WIDTH - LABELS[f].length())) + GAP;
            List<String> lines = wrapWords(value, valueChars);
            rows.add(label + lines.get(0));
            for (int i = 1; i < lines.size(); i++) {
                rows.add(INDENT + lines.get(i));
            }
        }
        return rows;
    }

    private static String repeat(String s, int n) {
        StringBuilder sb = new StringBuilder(s.length() * n);
        for (int i = 0; i < n; i++) sb.append(s);
        return sb.toString();
    }
}
