# Cash Counter Tool Design

Date: 2026-12-25
Status: Approved for implementation (user confirmed calendar-month history and asked to start)

## Goal

Add a third Mtools tool, **Cash Counter**, for bank cashiers: denomination-wise cash
counting (₹500, ₹200, ₹100, ₹50, ₹20, ₹10, ₹5 notes and ₹2, ₹1 coins), add saved
payment-app amounts, live totals, automatic receipt saving on Back, and receipt-style
history for the current calendar month.

## Scope

- Native Android framework Java only (no AndroidX/Material/third-party libraries).
- New Home tool card through `ToolRegistry`; new icon and orange accent tile.
- No new permissions; all data offline in internal app storage.
- Current blue/slate UI system, Roboto typography and button styles.
- No Done button, no extra options, no ₹2000 denomination.
- Keep package, app label, minSdk 24, target/compileSdk 34, Java 8, portrait.

## Screen 1 — Cash Counter

- Toolbar: title, subtitle, badge `LIVE` (or `EDIT` while editing a receipt).
- Top row: blue **Cash Total** summary card showing live cash total and piece count;
  a separate **History** button/chip on the right opens the History screen.
- Nine fixed rows, one per denomination, descending:
  - small custom note/coin illustration (colour-coded, original vector art; no real
    RBI scans)
  - denomination label (`₹500`) + `NOTE` / `COIN`
  - editable quantity field with `−` / `+` stepper buttons (0–99,9999? capped at
    999999)
  - live denomination amount (`qty × value`)
- **Payment Apps** section below cash rows:
  - saved app names are listed as rows with initial tile, name and rupee amount field
  - `Add App` opens a custom modern dialog; name is trimmed, whitespace-collapsed,
    max 28 characters, saved permanently and de-duplicated case-insensitively
  - app rows have a small remove icon with a custom confirmation dialog; removing an
    app removes it from saved names and current draft payment, but never alters already
    saved receipts
  - amounts reset to zero for every fresh count; names stay
- Sticky bottom summary bar: **Grand Total = Cash Total + Payment Apps Total**,
  breakdown line and auto-save hint.
- Every change updates amounts/totals immediately and schedules auto-save (~350 ms
  debounce, flushed on pause/finish). Draft persists across backgrounding/process death.

## Saving and Back behavior

- While a counting session is open, it is a **draft** stored in app files; nothing is
  added to History yet.
- Back (toolbar back or system back) finishes the session:
  - new draft with any value → creates a receipt with current date/time and next
    sequential number; draft clears
  - empty new draft → no receipt saved
  - edit draft → updates the same receipt in place, preserving id, number and original
    `createdAt`; sets `updatedAt`; no duplicate
  - edit draft zeroed completely → removes that receipt
- Home/recents/process death does not finish the count; the draft reopens next launch.

## Screen 2 — Cash History

- Separate screen opened from the counter's History button.
- Calendar month only: receipts from the current calendar month are shown, latest
  first. On every load/save, older-month receipts are pruned from storage. Payment-app
  names are never pruned.
- Month summary card: month/year label, total of current-month receipts, receipt count
  and Cash + Apps breakdown.
- Receipt list in receipt-style cards: receipt number, date/time, Grand Total, Cash and
  Apps chips, chevron; tap opens receipt detail.
- Clean empty state when no receipts exist for the current month.

## Screen 3 — Receipt Detail and Edit

- Receipt-paper style card: Mtools Cash Counter brand, receipt number, date/time, only
  non-zero denomination lines (small note/coin image, `₹500 × 20`, amount), payment-app
  lines, Cash Total, Payment Apps Total, highlighted Grand Total, edited timestamp when
  changed, auto-saved footer.
- `Edit Receipt` button loads that receipt into Cash Counter as an edit draft. Back
  updates same receipt; detail refreshes on return. If the receipt disappears (zeroed),
  return to History.
- If another draft is active when Edit is tapped, that draft is finalized safely first
  so no entered count is lost; the target receipt is then loaded for editing.

## Data and Persistence

Pure-Java domain classes (tested on JVM):

- `Denomination`: fixed 9 values with rupee value and NOTE/COIN kind.
- `CashCount`: quantities per denomination, payment amounts by saved app name, totals
  and emptiness.
- `Receipt`: immutable id, number, createdAt, updatedAt, count.
- `CashStoreData`: saved payment-app names, receipts (newest first), draft + edit id;
  add/remove apps, begin edit, finish draft, calendar-month pruning.
- `CashCodec`: versioned JSON encode/decode (small dependency-free JSON implementation)
  with string escaping and validation.
- `CashFormat`: Indian-grouped rupee/number formatting and date/time helpers.

Android-only:

- `CashRepository`: reads/writes `filesDir/cash_counter.json` atomically via temp file;
  recovers from corrupt/backup copy if possible. Internal files survive app updates.

## Tests

Append pure-Java domain tests to `AllTests.java` and compile new classes in
`scripts/run-tests.sh`: denominations, totals, payment apps normalization/dedupe,
finish new/edit/zero-remove, calendar-month pruning/timezone boundary, draft safety on
beginEdit, codec round-trip/escaping/malformed input, Indian number formatting, sorting.

## Release

Version `2.3.0` (`VERSION_CODE=11`), `release-notes.md`, README and Home badge updates.
All builds/tests/releases run in GitHub Actions with the existing release keystore.
