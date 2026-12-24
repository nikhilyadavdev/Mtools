package com.nikhilyadav.passbookmaker.update;

/** Latest GitHub release details used by the in-app updater. */
public final class UpdateRelease {
    private final String version;
    private final String apkUrl;
    private final String pageUrl;
    private final String notes;

    public UpdateRelease(String version, String apkUrl, String pageUrl, String notes) {
        this.version = version == null ? "" : version;
        this.apkUrl = apkUrl == null ? "" : apkUrl;
        this.pageUrl = pageUrl == null ? "" : pageUrl;
        this.notes = notes == null ? "" : notes;
    }

    public String version() {
        return version;
    }

    public String apkUrl() {
        return apkUrl;
    }

    public String pageUrl() {
        return pageUrl;
    }

    public String notes() {
        return notes;
    }

    public boolean hasApk() {
        return !apkUrl.trim().isEmpty();
    }
}
