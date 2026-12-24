package com.nikhilyadav.passbookmaker.update;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

/** Fetches the latest public GitHub release for Mtools using only the framework. */
public final class GitHubReleases {
    public static final String RELEASES_PAGE =
            "https://github.com/nikhilyadavdev/Mtools/releases/latest";
    private static final String LATEST_API =
            "https://api.github.com/repos/nikhilyadavdev/Mtools/releases/latest";
    private static final String USER_AGENT = "Mtools-Android";

    private GitHubReleases() {
    }

    public static UpdateRelease fetchLatest() throws Exception {
        HttpURLConnection conn = null;
        InputStream in = null;
        try {
            conn = (HttpURLConnection) new URL(LATEST_API).openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(15000);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            conn.setRequestProperty("User-Agent", USER_AGENT);
            conn.setInstanceFollowRedirects(true);
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) throw new Exception("GitHub API HTTP " + code);
            in = conn.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int total = 0;
            int n;
            while ((n = in.read(buf)) != -1) {
                total += n;
                if (total > 512 * 1024) throw new Exception("Release response too large");
                out.write(buf, 0, n);
            }
            return parse(new JSONObject(out.toString("UTF-8")));
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Exception ignored) {
                }
            }
            if (conn != null) conn.disconnect();
        }
    }

    static UpdateRelease parse(JSONObject json) throws Exception {
        if (json == null) return null;
        if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) return null;
        String tag = text(json, "tag_name");
        if (tag.isEmpty()) return null;
        String page = text(json, "html_url");
        String notes = text(json, "body");
        String apkUrl = "";
        JSONArray assets = json.optJSONArray("assets");
        if (assets != null) {
            for (int i = 0; i < assets.length(); i++) {
                JSONObject asset = assets.optJSONObject(i);
                if (asset == null) continue;
                String name = text(asset, "name");
                String url = text(asset, "browser_download_url");
                if (name.toLowerCase(Locale.ROOT).endsWith(".apk") && !url.isEmpty()) {
                    apkUrl = url;
                    break;
                }
            }
        }
        return new UpdateRelease(tag, apkUrl, page, notes);
    }

    private static String text(JSONObject json, String key) {
        if (json == null || !json.has(key) || json.isNull(key)) return "";
        Object value = json.opt(key);
        if (!(value instanceof String)) return "";
        return ((String) value).trim();
    }
}
