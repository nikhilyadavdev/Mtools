# Cash Counter Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a Cash Counter tool with denomination counting, persistent payment apps, auto-saved draft/receipt flow, calendar-month history and editable receipt detail.

**Architecture:** Pure-Java `cash` domain (`Denomination`, `CashCount`, `Receipt`, `CashStoreData`, `CashCodec`, `CashFormat`) tested without Android; Android `CashRepository` persists one versioned JSON file in `filesDir`; three Activities (`CashCounterActivity`, `CashHistoryActivity`, `ReceiptActivity`) plus custom layouts/drawables reuse `BaseToolActivity` and `UiDialogs`.

**Tech Stack:** Android framework Java (minSdk 24, Java 8), XML layouts/drawables, dependency-free JVM tests, GitHub Actions build.

**Spec:** `docs/superpowers/specs/2026-12-25-cash-counter-design.md`

## Global Constraints

- No AndroidX, Material, third-party libraries, WebView or HTML/PDF libraries.
- Keep package `com.nikhilyadav.passbookmaker`, label `Mtools`, minSdk 24, target/compileSdk 34, Java 8, portrait.
- No new permissions; data persists in internal app storage (`filesDir`, never cache).
- No Done button; no ₹2000 denomination; fixed nine rows.
- Calendar-month history; older-month receipts pruned; saved payment-app names never pruned.
- Builds/tests/releases run on GitHub Actions only; release version `2.3.0`, code `11`.

## Review Focus

- Editing an existing receipt and zeroing all values: Back must remove that receipt, never leave a zero receipt or create a duplicate.
- Calendar boundary with timezone: receipt at 23:59 on last day vs 00:00 on first day must prune correctly; app names remain.
- Starting Edit while another draft exists: current draft must be finalized before loading target so no count is lost.
- Corrupt/partial storage file: repository falls back safely; malformed codec input must not crash the app.
- Special characters in payment-app names (quotes, backslash, `&`, Unicode): JSON round-trip must preserve exact name and amounts.

---

### Task 1: Pure-Java cash domain and tests

**Files:**
- Create: `app/src/main/java/com/nikhilyadav/passbookmaker/cash/Denomination.java`
- Create: `app/src/main/java/com/nikhilyadav/passbookmaker/cash/CashCount.java`
- Create: `app/src/main/java/com/nikhilyadav/passbookmaker/cash/Receipt.java`
- Create: `app/src/main/java/com/nikhilyadav/passbookmaker/cash/CashFormat.java`
- Create: `app/src/main/java/com/nikhilyadav/passbookmaker/cash/CashStoreData.java`
- Modify: `tests/java/com/nikhilyadav/passbookmaker/AllTests.java`
- Modify: `scripts/run-tests.sh`

**Interfaces:**
- Produces: `Denomination.values()`, `Denomination.rupees()`, `Denomination.kind()`; `CashCount` getters/setters/totals; `Receipt` accessors; `CashStoreData` app/draft/receipt/prune/finish methods; `CashFormat` formatting methods.

- [ ] **Step 1: Write tests** in `AllTests.java` for denomination order/values, sample cash + payment totals (e.g. 20×₹500 + 10×₹200 + 5×₹100 + 1×₹1 coin, payment ₹2,500 → cash ₹12,501, grand ₹15,001), empty/zero handling, payment app normalize/dedupe/remove, finish new/edit/zero-remove, calendar-month prune with GMT boundary, draft safe beginEdit, newest-first sorting, and Indian formatting.
- [ ] **Step 2: Implement pure-Java domain classes** as specified; cap negative quantities/payment amounts to zero; normalize app names (trim, collapse whitespace, max 28, case-insensitive dedupe); `finishDraft(now)` creates numbered receipts, updates in place on edit preserving id/number/createdAt, removes empty edits, clears draft; `pruneForMonth(now, tz)` removes non-current-month receipts and clears stale edit id; `beginEdit(id, now)` finalizes any other active draft first and resumes same-target edit.
- [ ] **Step 3: Add classes to `scripts/run-tests.sh`** and update README test count after CI confirms.
- [ ] **Step 4: Commit** `feat: add cash counter domain model and tests`.

### Task 2: Versioned JSON codec and Android repository

**Files:**
- Create: `app/src/main/java/com/nikhilyadav/passbookmaker/cash/CashCodec.java`
- Create: `app/src/main/java/com/nikhilyadav/passbookmaker/cash/CashRepository.java`
- Modify: `tests/java/com/nikhilyadav/passbookmaker/AllTests.java`
- Modify: `scripts/run-tests.sh`

**Interfaces:**
- Consumes: Task 1 domain types.
- Produces: `CashCodec.encode(CashStoreData) -> String`, `CashCodec.decode(String) -> CashStoreData`; `CashRepository(Context).load()` / `boolean save(CashStoreData)`.

- [ ] **Step 1: Add codec tests** for full round-trip (saved apps, draft + edit id, receipts, special-character names), empty encode/decode, malformed JSON throws `IllegalArgumentException`.
- [ ] **Step 2: Implement dependency-free JSON codec** (objects, arrays, strings with escapes, integer longs, null) and strict schema validation (9 quantities, positive numbers, valid version).
- [ ] **Step 3: Implement `CashRepository`** using `filesDir/cash_counter.json`, temp file + rename, backup fallback `.bak` on read failure, UTF-8.
- [ ] **Step 4: Commit** `feat: persist cash counter data in internal storage`.

### Task 3: Cash Counter screen UI and logic

**Files:**
- Create: `app/src/main/java/com/nikhilyadav/passbookmaker/cash/CashCounterActivity.java`
- Create: `app/src/main/java/com/nikhilyadav/passbookmaker/cash/CashUi.java`
- Create: `app/src/main/res/layout/activity_cash_counter.xml`
- Create: `app/src/main/res/layout/item_cash_denomination.xml`
- Create: `app/src/main/res/layout/item_payment_app.xml`
- Create: `app/src/main/res/layout/dialog_add_payment_app.xml`
- Create: `app/src/main/res/layout/dialog_remove_payment_app.xml`
- Create: note/coin vector drawables `ic_note_500..ic_note_5`, `ic_coin_2`, `ic_coin_1`, `ic_cash_counter`, `ic_payment_app`
- Create: `bg_total_card`, `bg_summary_bar`, `bg_step_minus`, `bg_step_plus`, `bg_app_row`, `bg_app_initial`, `bg_icon_orange`, `ic_close`
- Modify: `AndroidManifest.xml`, `strings.xml`; `colors.xml` only if needed.

**Interfaces:**
- Consumes: `Denomination`, `CashCount`, `Receipt`, `CashStoreData`, `CashFormat`, `CashRepository`, `UiDialogs`, `BaseToolActivity`.
- Produces: `CashCounterActivity` (draft auto-save, Back commits draft, Add/Remove payment app dialogs, History button).

- [ ] **Step 1: Build XML layouts/drawables** matching the blue/slate design system: summary card, 9 dynamic rows with note image + stepper + amount, payment apps card with empty state, sticky grand total bar, custom add/remove dialogs; register Activity portrait in manifest.
- [ ] **Step 2: Implement `CashUi`** icon mapping and `CashCounterActivity` bind/scroll dynamic rows, live totals, debounced `Handler` save + flush on pause, toolbar/system Back commit via guarded `finish()`, History navigation, add/remove app dialogs, edit/LIVE badge.
- [ ] **Step 3: Static validation** via `aapt2 compile`, resource-reference checker, and `git diff --check`; commit `feat: add cash counter screen with payment apps`.

### Task 4: History and receipt detail/edit screens

**Files:**
- Create: `app/src/main/java/com/nikhilyadav/passbookmaker/cash/CashHistoryActivity.java`
- Create: `app/src/main/java/com/nikhilyadav/passbookmaker/cash/ReceiptActivity.java`
- Create: layouts `activity_cash_history.xml`, `item_receipt_card.xml`, `activity_receipt.xml`, `item_receipt_line.xml`
- Create drawables `bg_receipt_paper.xml`, `bg_receipt_total.xml`, `bg_dashed_line.xml`, `bg_empty_state.xml`
- Modify: `AndroidManifest.xml`, `strings.xml`.

**Interfaces:**
- Consumes: Task 1–3 classes (`ReceiptActivity.EXTRA_RECEIPT_ID` used by History/Edit); `CashStoreData.beginEdit`, `findReceipt`, `receipts`.
- Produces: month-filtered History list and receipt paper detail with Edit flow.

- [ ] **Step 1: Build history/receipt layouts/drawables** (month summary card, receipt cards, empty state, receipt paper with brand/meta/lines/totals/edit bar).
- [ ] **Step 2: Implement `CashHistoryActivity`**: load + prune + save on `onResume`, month summary, dynamic newest-first cards, tap opens `ReceiptActivity`, empty state.
- [ ] **Step 3: Implement `ReceiptActivity`**: load/prune, refresh on `onResume`, missing receipt exits, dynamic non-zero denomination/payment lines, edited note, Edit button finalizes active draft if needed then starts `CashCounterActivity` edit mode.
- [ ] **Step 4: Commit** `feat: add cash history and editable receipt screens`.

### Task 5: Home integration, release metadata, verification

**Files:**
- Modify: `ToolRegistry.java`, `HomeActivity.java`, `strings.xml`, `README.md`, `version.properties`, `release-notes.md`.

- [ ] **Step 1: Register Home tool card** with `ic_cash_counter`, `R.color.orange`, `CashCounterActivity`; make HomeActivity choose `bg_icon_orange` for orange accent.
- [ ] **Step 2: Bump to `2.3.0` / code `11`**, update `home_version`, concise release notes, README features/structure/test count/version.
- [ ] **Step 3: Full static validation** (aapt2 compile, XML/reference/ID checks, forbidden imports, diff check), commit, push `main`.
- [ ] **Step 4: Verify GitHub Actions** tests/build/signature/release `v2.3.0`: API vs downloaded digest, badging version/label/package, release cert SHA-256 `31e4dd9f…259418`, clean temp files.
