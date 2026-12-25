# Tool 1 Crash Fix + GitHub Auto-Update — Design

Date: 2026-12-24

## Intent

1. Fix the Passbook Maker (Tool 1) crash that happens as soon as the tool opens.
2. Let installed copies of Mtools update themselves from GitHub Releases, so future changes only need a push to `main` and do not require sharing APK files manually.
3. Move all builds off the user's phone into GitHub Actions.

## Root cause (Tool 1)

`PassbookActivity.bindViews()` assigned `R.id.tab_details` and `R.id.tab_preview` to
`TextView` fields, but those IDs belong to the `LinearLayout` tab containers. The
generated `checkcast TextView` throws `ClassCastException` during `onCreate`, before
the screen appears. The labels are `tab_details_label` / `tab_preview_label`.

Fix: keep the containers as `View` click targets and bind the two label `TextView`s
for styling.

## Update flow (approved)

- **Source:** GitHub Releases API, `GET /repos/nikhilyadavdev/Mtools/releases/latest`
  (public repo, HTTPS, `Org.json` from the Android framework, no third-party libs).
- **Check:** `HomeActivity` runs a silent background check on launch. If the latest
  release tag is newer than the installed `versionName` (numeric dot comparison), show
  an `AlertDialog`: "Update available vX.Y" with **Update** / **Later**.
- **Download:** in-app `HttpURLConnection` download of the release's `.apk` asset to
  `cacheDir/update/Mtools-update.apk`, shown with a horizontal progress dialog. Basic
  package-name check before install.
- **Install:** `ACTION_VIEW` with a `content://` URI from the existing `PdfProvider`
  (`update` kind, read-only, `application/vnd.android.package-archive`) plus
  `FLAG_GRANT_READ_URI_PERMISSION`. If Android 8+ blocks unknown sources, open
  `Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES` for Mtools; `HomeActivity.onResume` retries
  the pending installer once permission is granted. Otherwise launch the installer. Failures
  show a fallback to open the release page in a browser.
- **Permissions added:** `INTERNET` (update check/download) and
  `REQUEST_INSTALL_PACKAGES` (APK install). Tools themselves remain offline.
  `WRITE_EXTERNAL_STORAGE maxSdkVersion=28` stays unchanged.
- **Signing:** the existing debug keystore (`keystore/mtools-debug.keystore`) is
  committed so GitHub Actions produces APKs with the same signature as the installed
  v2.0 app. It is a debug key with known password, not a security boundary.
- **Versioning:** single source `version.properties` (`VERSION_NAME=2.1.1`,
  `VERSION_CODE=7`), read by `scripts/build-apk.sh`, Gradle, and the workflow. Home
  shows the installed version from `PackageManager`.
- **CI:** `.github/workflows/build-apk.yml` on every push to `main` (and manual
  dispatch): JDK 17, Android platform 34, run `scripts/run-tests.sh`, build
  `dist/Mtools-<version>.apk` via the manual script, upload artifact, then create the
  GitHub Release `v<version>` or refresh its APK asset if the release already exists.
  Future changes: bump `version.properties` if a new in-app update prompt is needed,
  commit, push to `main`.

## Approaches considered

- **In-app download + installer (picked):** matches "update without sharing APK";
  works in a few taps; needs INTERNET + install permission and a release asset.
- **Notify + browser:** fewer permissions, but user must download/install manually.
- **Gradle-based CI:** standard, but slower and adds more moving parts; manual script
  is already tested and fast, so CI uses it directly.

## Release / verification

- Push `main`; GitHub Actions runs tests and publishes Release `v2.1.1` with
  `Mtools-2.1.1.apk`.
- v2.0 does not contain the updater, so the first move to v2.1.1 is a one-time manual
  install from the release (or copied APK). Later bumps are prompted in-app.
