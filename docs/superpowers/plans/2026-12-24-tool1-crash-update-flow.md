# Tool 1 Crash Fix + GitHub Auto-Update Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fix the Passbook Maker crash on open and add GitHub Actions build/release plus in-app update notification/installation.

**Architecture:** Fix the two tab bindings in `PassbookActivity`. Add pure-Java `VersionCompare`, a GitHub Releases fetcher, and an `UpdateManager` that prompts, downloads the release APK into cache, and opens the Android installer through `PdfProvider`. Centralize the version in `version.properties`; a GitHub Actions workflow tests, builds with `scripts/build-apk.sh`, and publishes/uploads the release asset.

**Tech Stack:** Android framework Java 8 (no third-party libs), `HttpURLConnection`, `org.json`, framework `AlertDialog`/`ProgressDialog`, manual aapt2/d8 script, GitHub Actions, GitHub CLI.

**Spec:** `docs/superpowers/specs/2026-12-24-tool1-crash-update-flow-design.md`

## Global Constraints

- Pure Android framework Java only; no AndroidX/Material/third-party libraries; no WebView.
- Existing package `com.nikhilyadav.passbookmaker`, label `Mtools`, stable signing key SHA-256 `b098a9b8…7daebd`, authority `com.nikhilyadav.passbookmaker.files`.
- minSdk 24, target/compile 34, portrait; keep `WRITE_EXTERNAL_STORAGE maxSdkVersion=28`.
- Add only `INTERNET` and `REQUEST_INSTALL_PACKAGES`.
- All builds run in GitHub Actions; do not run local builds on the phone.
- Version `2.1.1`, versionCode `7`, APK `Mtools-2.1.1.apk`.

## Review Focus

- GitHub API offline/rate-limited/malformed JSON must never crash the app.
- Download interrupted or asset missing must dismiss progress and offer browser fallback.
- Installer blocked by "unknown sources" must guide to Mtools settings and not crash.
- Same/newer version must not prompt; tag `v2.1` vs installed `2.1` compares equal.
- Provider must only serve files under `cacheDir/update/`; reject traversal.

---

### Task 1: Fix Tool 1 crash

**Files:**
- Modify: `app/src/main/java/com/nikhilyadav/passbookmaker/passbook/PassbookActivity.java`

- [ ] Keep `tabDetails` / `tabPreview` as `View` click targets; add `tabDetailsLabel` / `tabPreviewLabel` `TextView` fields bound to `R.id.tab_details_label` / `R.id.tab_preview_label`; pass labels to `styleTab`.
- [ ] Audit other `findViewById` field types against layout XML (only these two mismatched).

### Task 2: Version single source + pure version compare

**Files:**
- Create: `version.properties`
- Create: `app/src/main/java/com/nikhilyadav/passbookmaker/update/VersionCompare.java`
- Create: `app/src/main/java/com/nikhilyadav/passbookmaker/update/UpdateRelease.java`
- Modify: `scripts/build-apk.sh`, `app/build.gradle.kts`, `scripts/run-tests.sh`, `tests/java/com/nikhilyadav/passbookmaker/AllTests.java`

- [ ] Test first in `AllTests`: `v2.1 > 2.0`; `v2.0 == 2.0.0`; `v2.10 > 2.9`; `v3 > 2.99`; blank/malformed not newer.
- [ ] Implement `VersionCompare.isNewer(String latest, String current)`.
- [ ] Implement immutable `UpdateRelease` (`version`, `apkUrl`, `pageUrl`, `notes`).

### Task 3: GitHub release fetch + update UI/install

**Files:**
- Create: `app/src/main/java/com/nikhilyadav/passbookmaker/update/GitHubReleases.java`
- Create: `app/src/main/java/com/nikhilyadav/passbookmaker/update/UpdateManager.java`
- Modify: `app/src/main/java/com/nikhilyadav/passbookmaker/PdfProvider.java`
- Modify: `app/src/main/java/com/nikhilyadav/passbookmaker/HomeActivity.java`
- Modify: `app/src/main/res/layout/activity_home.xml`, `app/src/main/res/values/strings.xml`, `app/src/main/AndroidManifest.xml`

- [ ] `GitHubReleases.fetchLatest()`: HTTPS GET latest release with `User-Agent`, read JSON, pick `.apk` asset (fallback `html_url`), return null on draft/prerelease/missing tag.
- [ ] `UpdateManager.checkOnLaunch(Activity)`: background thread, compare installed `versionName`, show update dialog on main thread; ignore network errors silently.
- [ ] Download to `cacheDir/update/Mtools-update.apk` with progress dialog, package-name validation, install via `PdfProvider` `update` kind; handle unknown-sources setting and browser fallback.
- [ ] `PdfProvider`: allow only `share`, `media`, `update`; update returns `application/vnd.android.package-archive`; openFile read-only outside media.
- [ ] Manifest permissions; Home dynamic version label + footer copy; strings.

### Task 4: CI workflow + keystore + docs

**Files:**
- Modify: `.github/workflows/build-apk.yml`, `.gitignore`, `README.md`
- Add: `keystore/mtools-debug.keystore` (force-add; same key as v2.0)

- [ ] Workflow on push to `main` and `workflow_dispatch`: install platform 34 if missing, set `ANDROID_JAR`/`D8_BIN`, run tests, run `scripts/build-apk.sh`, upload artifact, `gh release create`/`upload --clobber` for `vVERSION_NAME`.
- [ ] Commit design/plan docs and all changes; push `main`.
- [ ] Verify GitHub Actions run green and release `v2.1` has `Mtools-2.1.apk` asset with signer SHA-256 matching v2.0.
