# Modern UI Refresh + Custom Update Dialogs Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking. Local builds/tests are forbidden on the user's phone; verification runs on GitHub Actions.

**Goal:** Refresh all Mtools UI to a modern blue/slate system and replace default update dialogs with custom designed dialogs, shipping v2.2.0.

**Architecture:** Update `colors.xml`, `styles.xml`, shapes/ripples and icon sizes; polish all XML layouts preserving existing IDs; add `UiDialogs`, custom update/replace dialog layouts, pure-Java `UpdateNotes` formatter with unit tests; refactor `UpdateManager` and `IdPdfActivity` to use custom dialogs. Bump to `2.2.0`/`9`, push, verify CI release.

**Tech Stack:** Android framework Java 8, XML vector/shape/ripple drawables, pure-Java JVM tests, GitHub Actions.

**Spec:** `docs/superpowers/specs/2026-12-25-modern-ui-refresh-design.md`

## Global Constraints

- Package `com.nikhilyadav.passbookmaker`, label `Mtools`, minSdk 24 / target & compileSdk 34, Java 8.
- No AndroidX, Material, third-party libraries, WebView, or external font files; system Roboto only.
- No local heavy builds/downloads/tests on the phone; all build/test/release runs in GitHub Actions.
- Version `2.2.0`, versionCode `9`, asset `Mtools-2.2.0.apk`; keep stable signing key SHA-256 `b098a9b8b6f8ed6239724a2add234bf047d1d851a23f75424092b7d13b7daebd`.
- Preserve all existing view IDs, Passbook behavior (bank-logo toggle default OFF), Tool 2 flows.

## Review Focus

- Very long or markdown-heavy release notes: must display cleanly in update dialog, never raw `**`/`##`, and stay bounded in height.
- Activity finishing/destroyed during update check or download: custom dialogs must not crash or leak; dismiss safely.
- Missing network/content-length: progress dialog must stay indeterminate until size is known, then show percent.
- Small screens (360dp width): dialog card, 2-column tools grid, 4-button IdPdf action rows, and Passbook bottom actions must fit without clipped text.
- Android 15 (API 35) device with targetSdk 34: new ripples/dialog window params/switch/EditText styling must render and interact correctly; signing/update compatibility preserved.

---

### Task 1: Design system foundation

**Files:**
- Modify: `app/src/main/res/values/colors.xml`
- Modify: `app/src/main/res/values/styles.xml`
- Modify/create: `app/src/main/res/drawable/bg_*.xml`, `progress_update.xml`, `ic_download.xml`, `ic_share.xml`, `ic_reset.xml`
- Create: `app/src/main/java/com/nikhilyadav/passbookmaker/util/UiDialogs.java`

**Interfaces:**
- Produces: color names (`primary #2563EB`, `primary_dark #1E40AF`, `primary_light #3B82F6`, `primary_tint #EFF6FF`, `bg #F4F7FB`, `text #0F172A`, `muted #64748B`, `outline #E2E8F0`, plus semantic colors), styles `TextAppearance.Mtools.*`, `Widget.Mtools.Button.*`, drawables `bg_btn_primary`, `bg_btn_tonal`, `bg_btn_ghost`, `bg_btn_danger`, `bg_btn_soft`, `bg_action_pill`, `bg_dialog`, `bg_dialog_header`, `bg_dialog_icon_circle`, `bg_dialog_icon_soft`, `bg_dialog_icon_warn`, `bg_dialog_notes`, `bg_version_chip`, `bg_version_chip_new`, `bg_thumb`, `progress_update`; `UiDialogs.createCard(Activity, int)` returns `Dialog`, `UiDialogs.showCentered(Activity, Dialog)`.

- [ ] Update palette and typography/theme styles.
- [ ] Create/refresh ripple-aware button, card, input, chip, header, dialog and progress drawables; resize button compound icons (download/share 20dp, reset 16dp).
- [ ] Add `UiDialogs` for centered transparent-window card dialogs (width min(screen-40dp, 420dp), dim 0.55).

### Task 2: Screen UI refresh

**Files:**
- Modify: `app/src/main/res/layout/activity_home.xml`, `item_tool_card.xml`, `view_toolbar.xml`
- Modify: `app/src/main/res/layout/activity_passbook.xml`
- Modify: `app/src/main/res/layout/activity_id_pdf.xml`, `activity_crop.xml`, `activity_arrange.xml`
- Modify: `app/src/main/java/com/nikhilyadav/passbookmaker/BaseToolActivity.java`
- Modify: `app/src/main/java/com/nikhilyadav/passbookmaker/idpdf/ArrangeView.java`

- [ ] Home: rounded gradient hero, refreshed header typography/version pill, modern tool cards with tonal action pill, footer.
- [ ] Shared toolbar: circle back button, bolder title/subtitle, pill badge.
- [ ] Passbook: modern intro/section/reset pill, filled 48dp inputs + larger labels, segmented nominee, bank-logo card, chips, preview cards/stats, gradient Download + tonal-blue Share, modern tabs. Preserve every ID and existing binding.
- [ ] IdPdf: modern slot cards, clipped rounded thumbnails, dashed empty slot, tonal gallery/crop, ghost camera/replace, soft-red remove, gradient Arrange CTA.
- [ ] Crop/Arrange: dark glass secondary buttons, gradient Done, modern quick chips, bottom actions matching Passbook; align `ArrangeView` colors with new palette; update `BaseToolActivity` snackbar to slate pill + sans-serif-medium.

### Task 3: Custom update dialogs + notes formatter

**Files:**
- Create: `app/src/main/res/layout/dialog_update.xml`, `dialog_update_progress.xml`, `dialog_update_message.xml`, `dialog_replace_image.xml`
- Create: `app/src/main/java/com/nikhilyadav/passbookmaker/update/UpdateNotes.java`
- Modify: `app/src/main/java/com/nikhilyadav/passbookmaker/update/UpdateManager.java`
- Modify: `app/src/main/java/com/nikhilyadav/passbookmaker/idpdf/IdPdfActivity.java`
- Modify: `app/src/main/res/values/strings.xml`
- Modify: `tests/java/com/nikhilyadav/passbookmaker/AllTests.java`

**Interfaces:**
- `UpdateNotes.format(String raw, int maxChars)` pure-Java returns cleaned notes: drop markdown headings/blank lines, strip `**`/`__`/backticks, `-`/`*` bullets → `• `, truncate with `…` when over limit; empty → `""`.
- UpdateManager uses `UiDialogs` + custom dialogs for update prompt, progress (custom `ProgressBar`), install-permission prompt and download-failure prompt; no `AlertDialog`/`ProgressDialog`.
- IdPdf replaces default AlertDialog with `dialog_replace_image.xml`.

- [ ] Add strings: `update_dialog_subtitle`, `update_whats_new`, `update_installed_label`, `update_latest_label`, `update_no_notes`, `update_progress_subtitle`, `update_progress_waiting`, `update_close`, `replace_subtitle`.
- [ ] Add `UpdateNotes` tests in `AllTests`: markdown cleanup/bullets, truncation, null/blank returns empty.
- [ ] Add dialog XMLs and wire UpdateManager progress callbacks (`ProgressUi` holder with Dialog, ProgressBar, TextView) + failure/permission modern dialogs + cancel listeners.
- [ ] Add replace-image dialog to IdPdfActivity.

### Task 4: Version, docs, release verification

**Files:**
- Modify: `version.properties` (`2.2.0` / `9`), `app/src/main/res/values/strings.xml` (`home_version` v2.2.0), `release-notes.md`, `README.md`
- Add: design + plan docs.

- [ ] Bump version and document new UI/update flow.
- [ ] Static checks (XML parse, R refs, IDs, no AndroidX), `git diff --check`; commit/push `main`.
- [ ] Verify GitHub Actions success, release v2.2.0 asset digest vs downloaded SHA-256, manifest version/icon/permissions, signature SHA-256; remove temp files.
