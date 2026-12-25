# Mtools — Passbook bank-logo toggle + multi-tool app icon (Design)

Date: 2026-12-25

## Intent

1. Add a toggle in Passbook Maker to turn the Baroda U.P. Bank watermark/logo
   ON or OFF in the live A4 preview and exported/shared PDF.
2. Replace the old passbook+rupee launcher icon with a multi-tool 2×2 tools-grid
   logo, and use the same mark in the Home header.
3. Ship as v2.1.2 through the existing GitHub Actions release pipeline, so
   v2.1.1 users get it via the in-app updater.

## User decisions

- Bank logo toggle: **default OFF** (fresh install/first open has watermark hidden);
  user can switch it ON. The choice is remembered with `SharedPreferences`.
- App logo: **2×2 tools grid** — four clean white rounded tiles on a blue gradient
  background, with blue glyphs: passbook page, image/ID card, PDF download, wrench.

## Behaviour

- A card row in the Details tab: "Bank logo (watermark)" with description and an
  Android framework `Switch`. Tapping either the row or switch toggles it.
- Preview: `PassbookPreviewView.setShowWatermark(boolean)` gates the watermark in
  `PassbookPageRenderer.draw` (passes `null` when OFF).
- Export: `PassbookActivity.exportPdf()` passes `null` watermark when OFF; same PDF
  bytes are used for Download and Share.
- Toggle state is independent of Reset (Reset keeps resetting form defaults only).
- Default preference: prefs file `mtools_passbook`, key `show_bank_logo`, default `false`.

## App icon

- Adaptive icon (API 26+): `mipmap-anydpi-v26/ic_launcher.xml` and
  `ic_launcher_round.xml` using gradient background
  `drawable/ic_launcher_background.xml` + vector foreground
  `drawable/ic_launcher_foreground.xml` (108dp viewport; 44-unit centered grid
  inside the 66dp safe circle).
- Legacy PNGs: replace `mipmap-xxxhdpi/ic_launcher.png` (432×432 full-bleed
  gradient) and add `mipmap-xxxhdpi/ic_launcher_round.png` (circular).
- Home header: new `drawable/ic_mtools.xml` (white tiles + blue glyphs) replaces
  the white passbook icon in the app bar brand tile.
- Manifest: keep `android:icon="@mipmap/ic_launcher"` and add
  `android:roundIcon="@mipmap/ic_launcher_round"`.

## Version / delivery

- `VERSION_NAME=2.1.2`, `VERSION_CODE=8`; update `release-notes.md` and README.
- No local heavy builds; GitHub Actions runs tests, builds signed APK, publishes
  Release `v2.1.2` asset `Mtools-2.1.2.apk`.

## Approaches considered

- Native `Switch` row in Details (picked): simplest, framework-only, consistent
  with existing Material Light theme and accessible.
- Custom segmented ON/OFF text buttons: matches Nominee control but more code for
  a boolean setting.
- Icon only as PNG: faster but blurry on adaptive launchers; adaptive vector
  foreground + legacy PNGs gives crisp Android 15 rendering and API 24 fallback.
