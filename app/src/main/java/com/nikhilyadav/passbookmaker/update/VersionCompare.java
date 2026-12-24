package com.nikhilyadav.passbookmaker.update;

/** Numeric dot-segment comparison for release tags such as "v2.1" and "2.0.3". */
public final class VersionCompare {
    private VersionCompare() {
    }

    /** True only when latest parses and is strictly greater than current. */
    public static boolean isNewer(String latest, String current) {
        int[] a = parse(latest);
        int[] b = parse(current);
        if (a == null || b == null) return false;
        int count = Math.max(a.length, b.length);
        for (int i = 0; i < count; i++) {
            int left = i < a.length ? a[i] : 0;
            int right = i < b.length ? b[i] : 0;
            if (left > right) return true;
            if (left < right) return false;
        }
        return false;
    }

    static int[] parse(String raw) {
        if (raw == null) return null;
        String s = raw.trim();
        if (s.startsWith("v") || s.startsWith("V")) s = s.substring(1);
        int cut = s.length();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '-' || c == '+') {
                cut = i;
                break;
            }
        }
        s = s.substring(0, cut);
        if (s.isEmpty()) return null;
        String[] parts = s.split("\\.", -1);
        int[] out = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];
            if (part.isEmpty()) return null;
            int value = 0;
            for (int j = 0; j < part.length(); j++) {
                char c = part.charAt(j);
                if (c < '0' || c > '9') return null;
                if (value > 100000000) return null;
                value = value * 10 + (c - '0');
            }
            out[i] = value;
        }
        return out;
    }
}
