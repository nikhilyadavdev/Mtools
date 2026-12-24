package com.nikhilyadav.passbookmaker.util;

import java.util.Locale;
import java.util.regex.Pattern;

/** Pure-Java file-name and MIME helpers shared by the provider and PDF actions. */
public final class FileNames {
    private static final Pattern UNSAFE = Pattern.compile("[^A-Za-z0-9._-]");

    private FileNames() {
    }

    public static String safePdfName(String name, String fallback) {
        String candidate = name == null ? "" : name.trim();
        if (candidate.isEmpty()) {
            candidate = fallback == null ? "" : fallback.trim();
        }
        if (candidate.isEmpty()) candidate = "file.pdf";
        String safe = UNSAFE.matcher(candidate).replaceAll("_");
        if (!safe.toLowerCase(Locale.ROOT).endsWith(".pdf")) safe = safe + ".pdf";
        return safe;
    }

    public static String mimeFor(String name) {
        if (name == null) return "application/octet-stream";
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".pdf")) return "application/pdf";
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".webp")) return "image/webp";
        if (lower.endsWith(".gif")) return "image/gif";
        return "application/octet-stream";
    }
}
