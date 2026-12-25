package com.nikhilyadav.passbookmaker.update;

/**
 * Cleans GitHub Release markdown into short, readable notes for the update
 * dialog. Pure Java so it can be unit-tested on the JVM.
 */
public final class UpdateNotes {
    private UpdateNotes() {
    }

    public static String format(String raw, int maxChars) {
        if (raw == null) return "";
        String[] lines = raw.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("#")) {
                if (out.length() > 0) break;
                continue;
            }
            if (line.startsWith("```")) continue;
            if (isRule(line)) continue;
            boolean bullet = line.startsWith("- ") || line.startsWith("* ");
            if (bullet) line = line.substring(2).trim();
            line = cleanInline(line);
            if (line.isEmpty()) continue;
            if (out.length() > 0) out.append('\n');
            if (bullet) out.append("• ");
            out.append(line);
        }
        String result = out.toString().trim();
        if (maxChars > 0 && result.length() > maxChars) {
            if (maxChars == 1) return "…";
            result = result.substring(0, maxChars - 1).trim() + "…";
        }
        return result;
    }

    private static boolean isRule(String line) {
        if (line.length() < 3) return false;
        char first = line.charAt(0);
        if (first != '-' && first != '*' && first != '_' && first != '=') return false;
        for (int i = 1; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c != first && c != ' ') return false;
        }
        return true;
    }

    private static String cleanInline(String text) {
        String s = text.replace("**", "").replace("__", "").replace("`", "");
        return s.replaceAll("\\s+", " ").trim();
    }
}
