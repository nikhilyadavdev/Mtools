# Passbook Bank-Logo Toggle + Multi-Tool Icon Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [x]`) syntax for tracking.

**Goal:** Add a persisted bank-logo ON/OFF toggle to Passbook Maker and release v2.1.2 with a new 2×2 multi-tool app icon.

**Architecture:** `PassbookActivity` owns `showBankLogo` loaded from `SharedPreferences`, binds a `Switch` row in the Details tab, calls `PassbookPreviewView.setShowWatermark`, and passes `null` watermark to `PassbookPdfWriter` when OFF. New adaptive/legacy launcher assets + `ic_mtools.xml` replace the old icon and Home header mark. CI builds and publishes via existing workflow.

**Tech Stack:** Android framework Java 8 (no AndroidX/third-party libs), XML vector/shape drawables, PIL-generated legacy PNGs, GitHub Actions.

**Spec:** `docs/superpowers/specs/2026-12-25-passbook-logo-and-app-icon-design.md`

## Global Constraints

- Package `com.nikhilyadav.passbookmaker`, label `Mtools`, minSdk 24 / target 34 / Java 8.
- No AndroidX/Material/third-party libraries; Android framework only.
- No local heavy builds on the phone; all builds/tests/releases run on GitHub Actions.
- Version `2.1.2`, versionCode `8`, asset `Mtools-2.1.2.apk`.
- Preserve tool 1/tool 2 features and signing key compatibility.

## Review Focus

- Toggle default is OFF on fresh install; toggling ON persists across app restarts.
- Preview updates immediately on toggle; PDF Download and Share both omit/keep logo.
- Reset button does not unexpectedly flip the bank logo setting.
- Home header/app icon render cleanly on Android 15 adaptive mask and small 24dp size.
- Release v2.1.2 asset is downloadable and signed with same debug cert.

---

### Task 1: Passbook bank-logo toggle

**Files:**
- Modify: `app/src/main/java/com/nikhilyadav/passbookmaker/passbook/PassbookActivity.java`
- Modify: `app/src/main/java/com/nikhilyadav/passbookmaker/passbook/PassbookPreviewView.java`
- Modify: `app/src/main/res/layout/activity_passbook.xml`
- Modify: `app/src/main/res/values/strings.xml`

- [x] Add `showBankLogo` boolean, prefs load/save (`default false`), `Switch` + row bindings, row/switch toggle listener; call `render()`.
- [x] In `render()`, call `preview.setShowWatermark(showBankLogo)`.
- [x] Add `setShowWatermark(boolean)` to `PassbookPreviewView`; in `onDraw` pass `showWatermark ? watermark : null` to renderer.
- [x] In `exportPdf()`, load watermark only if `showBankLogo`; else pass `null`.
- [x] Add card row with native `Switch` (`switch_bank_logo`) in Details panel; strings `passbook_bank_logo`, `passbook_bank_logo_desc`, `passbook_bank_logo_state_on/off` if needed.

### Task 2: Multi-tool launcher + Home header icon

**Files:**
- Create: `app/src/main/res/drawable/ic_launcher_background.xml`
- Create: `app/src/main/res/drawable/ic_launcher_foreground.xml`
- Create: `app/src/main/res/drawable/ic_mtools.xml`
- Create: `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`
- Create: `app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml`
- Modify/Create: `app/src/main/res/mipmap-xxxhdpi/ic_launcher.png`, `ic_launcher_round.png`
- Modify: `app/src/main/res/layout/activity_home.xml`
- Modify: `app/src/main/AndroidManifest.xml`

- [x] Generate vector foreground: white 2×2 tile grid with blue passbook/image/download/wrench glyphs in 108 viewport safe zone.
- [x] Add adaptive icon XMLs + gradient background drawable; generate matching 432px legacy PNG + round PNG.
- [x] Replace Home brand ImageView `ic_passbook` with `ic_mtools` (no white tint).
- [x] Add `android:roundIcon="@mipmap/ic_launcher_round"` to manifest.

### Task 3: Version bump, docs, release + verification

**Files:**
- Modify: `version.properties` (`2.1.2` / `8`)
- Modify: `release-notes.md`, `README.md`
- Add: design/plan docs

- [x] Static checks: XML parse, R.string/R.id refs, bash syntax, git diff check, inspect PNG preview.
- [x] Commit and push `main`; verify GitHub Actions run success, tests 23 passed, signer SHA-256 matches, release `v2.1.2` asset uploaded, download/hash/metadata verify.
- [x] Report first manual update from v2.1.1 via in-app prompt or release asset.
