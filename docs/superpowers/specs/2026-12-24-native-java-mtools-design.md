# Mtools v2.0 — Full Native Java Rewrite + Tools Grid

Date: 2026-12-24
Status: Awaiting human approval

## Intent and why

Mtools is currently a single-WebView Android wrapper: `MainActivity` loads one 165 KB
`assets/index.html` that contains the UI, preview, PDF generator and watermark. The
owner wants the app fully native Java so that Android controls are directly
accessible and new tools with separate jobs can be added over time. The first
release of that structure ships a **Home screen with a tools grid** and two tools:

1. **Passbook Maker** — the existing account-details → A4 PDF tool, unchanged in
   behaviour and look.
2. **Image to A4 PDF** — pick two ID-card sides (or any images), crop each, adjust
   size, freely arrange them on one A4 page, then save/share a single-page PDF.

## Goals

- App shell, UI, preview and PDF generation are all native Java / Android framework
  code; no WebView and no `index.html` at runtime.
- Home screen shows a grid of tool cards; tapping a card opens that tool.
- Tool 1 preserves every Passbook Maker rule: A4 210×297 mm, text block within
  8.5 cm of page top, 13 pt max with 0.5 pt auto-shrink down to 6 pt, right margin
  15 mm, left 55 mm, top 15 mm, 180° flipped/right-anchored lines, Courier Prime,
  auto-UPPERCASE, defaults (personal fields blank, IFSC `BARB0BUPGBX`, MICR
  `273454062`, Nominee `NO`), Reset, faint grayscale Baroda logo watermark
  (51 mm wide, 9 % opacity, centre at 92 mm from left / 43 mm from top, rotated
  180°), live preview with guides/stats, Download (`bank-details.pdf` in Downloads)
  and Share (PDF via Android share sheet).
- Tool 2 lets the user add up to two images (gallery or camera), crop each with a
  crop tool, rotate, then arrange them on an A4 canvas by dragging and resizing
  from corners, see sizes in mm, and save/share a one-page A4 PDF.
- Adding a future tool later means adding one Activity (or screen flow), an icon,
  and one entry in a single tool registry — no changes to Home layout code.

## Non-goals

- OCR, auto-fill from photos, cloud sync, accounts, internet access.
- Persisting form values or tool sessions across app restarts.
- Multi-page PDFs for Tool 2 (output is always exactly one A4 page).
- Importing/editing existing PDFs.
- Changing the existing internal Application ID or signing key.
- Redesigning Tool 1's visual language; it is ported, not redesigned.
- Adding any other tools now (owner said "next tools later").

## Anti-goals (would make this a failure)

- Keeping WebView/HTML as the hidden renderer for either tool.
- Adding third-party/AndroidX/Material dependencies (breaks manual APK build and
  offline constraint).
- Changing Tool 1 PDF geometry or watermark placement so it no longer matches the
  verified v1.3 output.
- Tool 2 producing blurry, stretched, or clipped images on the PDF.

## Constraints

- Pure Android framework Java (no AndroidX, no Material Components, no external
  libraries), Java 8 source/target, minSdk 24, target/compile 34.
- Must keep building with `scripts/build-apk.sh` (aapt2 + javac + d8 + zipalign +
  apksigner) using only `android.jar` and local resources. XML layouts/drawables
  and vector drawables are allowed (aapt2 already compiles `res/`).
- Keeps existing Application ID `com.nikhilyadav.passbookmaker` and the stable
  debug keystore `keystore/mtools-debug.keystore` so v1.3 installs upgrade.
- No internet permission; only existing maxSdk 28 `WRITE_EXTERNAL_STORAGE` for
  old-Android Downloads saving.
- Portrait orientation throughout.
- Existing PDF provider authority `com.nikhilyadav.passbookmaker.files` stays.

## Approaches considered (owner picked A)

- **A. Pure framework Java, native Views + custom Canvas + `PdfDocument`** — picked.
  Manual build keeps working, APK stays small and fully offline, and every control
  is directly available in Java/XML. Cost: we style cards/buttons/tabs ourselves
  and write our own crop/arrange views.
- **B. Gradle + AndroidX/Material/CameraX** — richer ready widgets, but manual
  build breaks, APK grows several MB, and builds depend on network downloads.
- **C. Pure framework code but Gradle as primary build** — same code as A, but
  Gradle network dependency is unnecessary; manual script remains simpler.

## Design

### App shell and navigation

- `HomeActivity` (launcher, exported): gradient header (Mtools, subtitle
  "Tools", badge "A4"? use no badge or "v2.0"), subtitle "Sab tools ek jagah",
  then a **2-column tools grid** of cards inside a scroll container. Each card
  shows an icon tile, tool title, one-line description and a small chevron. Cards
  use the existing palette (`#1565C0` primary, `#0D47A1` dark, `#E7F1FF` tint,
  `#F3F6FB` bg, white cards, `#17212E` text, `#66758A` muted, `#D5DEEA` outline).
- `ToolRegistry` provides an ordered `List<ToolSpec>`; `ToolSpec` = id, title,
  subtitle, icon resource, accent color, target `Class<? extends Activity>`.
  `HomeActivity` builds the grid solely from this list. Initial entries:
  1. `passbook` — "Passbook Maker" / "Account details → passbook-style A4 PDF".
  2. `idpdf` — "Image to A4 PDF" / "2 images, crop + arrange on one A4 page".
  Adding a tool = new Activity + icon + one `ToolSpec` line.
- `BaseToolActivity` (abstract, extends `Activity`): shared gradient app bar with
  back arrow, tool title/subtitle, content area, snackbar helper, PDF save/share
  helper calls. Back arrow returns to `HomeActivity`; system back behaves the same
  (Tool 1 returns Home from either tab; Tool 2 steps back through its flow).
- All screens portrait; `windowSoftInputMode="adjustResize"` for the Passbook
  form.

### Shared PDF/file plumbing

- `PdfStore` (or extended `PdfProvider`) keeps authority
  `com.nikhilyadav.passbookmaker.files` and serves:
  - `cache/share/<name>` read-only for outgoing PDFs (MIME `application/pdf`).
  - `cache/media/<name>` read/write for camera capture and crop temp images
    (MIME inferred: `image/jpeg`, `image/png`).
  Uses `content://com.nikhilyadav.passbookmaker.files/...` URIs; share intents use
  `ClipData` + `FLAG_GRANT_READ_URI_PERMISSION` as today.
- Download saving reuses the current `MediaStore.Downloads` (API 29+) and
  `getExternalFilesDir(DIRECTORY_DOWNLOADS)` (API 24–28) logic, showing the same
  "PDF saved: ..." toast/snackbar.
- PDF pages use Android `android.graphics.pdf.PdfDocument` with A4 page size in
  points: 595.28 × 841.89 pt (`210/25.4*72`, `297/25.4*72`). One page per output.

### Tool 1 — Passbook Maker (native port)

**Files/classes (suggested):**
- `PassbookActivity` — screen with existing visual structure: gradient app bar
  (Mtools / "Account details → A4 PDF", badge "A4"), Details tab and Preview tab
  with bottom navigation, fixed action bar with **Download PDF** and **Share**,
  snackbar. Details tab: intro card, "Account Details" heading + Reset link, white
  card form with 8 fields (label + input), segmented Yes/No for Nominee, chips row.
  Preview tab: heading + size pill, white preview card with A4 page, legend, 4 stat
  cards, note text with free-space line.
- `PassbookFormModel` — field ids/labels/defaults, `getValues()` returning trimmed,
  whitespace-collapsed, UPPERCASE strings; `nominee` defaults `NO`; Reset restores
  defaults. Inputs: `InputFilter.AllCaps`-like uppercase on text change (preserve
  cursor), single-line fields (address is single-line too, matching HTML `<input>`).
- `PassbookLayoutEngine` — pure Java port of `computeLayout()`:
  - constants `PAGE_W=210`, `PAGE_H=297`, `LIMIT_FROM_TOP=85`, `TOP=15`,
    `RIGHT=15`, `LEFT=55`, `BOTTOM=15`, `BASE_SIZE=13`, `MIN_SIZE=6`,
    `LABEL_WIDTH=14`, `GAP=" : "`, `INDENT=17 spaces`, `LINE_HEIGHT=1.35`,
    `MM_PER_PT=25.4/72`.
  - `availW = max(20, PAGE_W - LEFT - RIGHT) = 140 mm`;
    `limit = LIMIT_FROM_TOP - TOP = 70 mm`;
    `charW = 0.6 * sizePt * MM_PER_PT`;
    `maxChars = floor(availW / charW)`;
    `valueChars = max(6, maxChars - (LABEL_WIDTH + GAP.length()))` (GAP.length = 3);
    rows = for each field: label padded with spaces to 14 chars + `" : "` + wrapped
    value first line, continuation lines = 17 spaces + wrapped line; word wrap on
    whitespace, width in characters = `valueChars`; empty value gives `""` line.
    `h = rows.size() * LINE_HEIGHT * size * MM_PER_PT`; fit when
    `h <= limit && maxRowLen * charW <= availW + 0.01`; shrink by 0.5 pt down to 6.
  - Output: rows, fontSizePt, lineHeightMm, textHeightMm, textBottomMm,
    usedWidthMm, freeHeightMm (`PAGE_H - TOP - h - BOTTOM`), insideLimit.
  - Verification target: with v1.2 defaults it must produce the same row count and
    font size (13 pt) as the HTML engine. Unit-test on JVM with a small test main.
- `PassbookPageRenderer` — draws A4 content in mm coordinates onto any `Canvas`
  through a supplied `mmToPx` scale transform, shared by preview and PDF:
  - Watermark first: grayscale Baroda logo image, width 51 mm, height
    `51 * 509 / 520 = 49.92 mm`, centre x=92 mm, y=43 mm from top, rotated 180°
    about its centre, alpha 0.09 (paint alpha 23). Asset is a grayscale PNG
    (`assets/baroda_watermark.png`, derived from current HTML watermark image;
    full logo, not cropped).
  - Text: Courier Prime typeface from `assets/fonts/CourierPrime-Regular.ttf`
    (extracted from HTML base64), colour `#3F3F3F` (0.247 gray), size in pt scaled
    to canvas; for each row `i` of `n`: baseline and y exactly as current PDF:
    `L = lineHeight * size`; `topY = pageH - TOP*mm`;
    `baseline = (L - 0.786*size)/2 + 0.629*size`;
    `y = topY - (n-1-i)*L - baseline`;
    `rightX = (PAGE_W - RIGHT)*mm`;
    draw with canvas transform `translate(rightX, y); rotate(180°); drawText(row,
    0, 0, paint)` (x axis runs leftwards because of 180° rotation).
  - Preview-only overlays: red 8.5 cm limit zone (top 0, left 55 mm, width 140 mm,
    height 85 mm), green text footprint box (top 15 mm, right 15 mm,
    `usedWidthMm × textHeightMm`), orange free-space box (from bottom of text to
    bottom margin, only when free height > 3 mm) with cm labels, plus legend and
    stat cards. Watermark previewed at 9 % opacity too. Page white with subtle
    border/elevation on `#F3F6FB` background. Preview scales the 210 mm page to fit
    available width, preserving aspect.
- `PassbookPdfWriter` — renders watermark + text only (no guides) into one A4
  `PdfDocument` page; writes to byte[]/file. Download → `bank-details.pdf`; Share →
  same bytes to `cache/share/bank-details.pdf` and chooser.
- Tabs: switching to Preview recomputes layout; text change while on Details is
  reflected when Preview opens. Reset shows "Default details restore ho gayi"
  snackbar. Nominee selector Yes/No updates hidden model value.

**PDF fidelity check:** after implementation, generate a sample PDF and verify
with PyMuPDF/pypdf: 1 page, ~209.9–210 × 297 mm, watermark image present, 8 text
lines at 13 pt, right-aligned at 15 mm, all within top 8.5 cm, visually 180°
flipped; compare rendered PNG against the v1.3 HTML PDF for placement.

### Tool 2 — Image to A4 PDF

**Flow:** `IdPdfActivity` (image slots) → `CropActivity` (per image) →
`ArrangeActivity` (A4 arrange + export).

**`IdPdfActivity`:**
- Gradient app bar "Image to A4 PDF" / "2 images → crop → arrange → PDF".
- Two slot cards: **Image 1 (Front)** and **Image 2 (Back)**. Empty slot has
  Gallery and Camera buttons. Filled slot shows thumbnail, size/orientation info,
  and buttons **Crop**, **Replace** (gallery/camera), **Remove**.
- Gallery: `ACTION_OPEN_DOCUMENT` (`image/*`) with `CATEGORY_OPENABLE`; decode
  with sampling (max dimension ~2048 px) and apply EXIF orientation. Camera:
  `MediaStore.ACTION_IMAGE_CAPTURE` with `EXTRA_OUTPUT` to a temp JPEG URI via the
  provider; if no camera app, snackbar error; cancel leaves slot unchanged.
- Selecting/replacing an image opens the cropper immediately; cancelling crop
  leaves the previous cropped image (or empty slot) intact.
- Primary button **Arrange on A4** enabled with at least 1 image (both expected).
  It carries cropped temp files to `ArrangeActivity` (paths in cache dir; no
  bitmaps in Intent).
- Temp files live under `cacheDir/idpdf/`; cleaned when a new session starts or
  after successful export/share on leaving the tool.

**`CropActivity`:**
- Full-screen editor: image fitted/centred on dark background; crop rectangle
  overlay with white border, dark scrim outside, 3×3 grid lines; drag inside rect
  to move, drag any of 4 corner handles to resize (free aspect, clamped to image
  bounds, min 32 px side).
- Toolbar: Cancel, Rotate 90° (clockwise, updates working bitmap), Reset (full
  image), Done.
- Done crops to the current rectangle at full source resolution (or capped to
  ~2048 px), saves PNG/JPEG in `cacheDir/idpdf/`, returns path via
  `setResult`/`onActivityResult`. Back press = Cancel.

**`ArrangeActivity`:**
- App bar "Arrange on A4" / "Drag to move · corner se resize"; top quick-action
  row: **Side by side**, **Stack**, **Reset**; bottom action bar:
  **Download PDF**, **Share**.
- A4 canvas view: light background, white A4 portrait page with subtle border,
  scaled to fit available area (mm↔px transform shared with PDF writer). Each
  placed image is drawn at its mm rectangle, clipped to page; selected image gets
  blue border + 4 corner handles; tap selects, empty tap deselects; drag body
  moves; drag corner resizes proportionally around opposite corner; live size
  chip shows `W × H mm` while moving/resizing.
- Constraints: aspect ratio always preserved from cropped image; min width 10 mm;
  resizing keeps rectangle inside the page; moving clamps rectangle inside page
  (no off-page content so PDF matches preview); rounding to 0.1 mm internally.
- Initial layout: 2 images → side by side within 10 mm side / 15 mm top margins
  (gap 8 mm, each max width 91 mm, preserve aspect); 1 image → centred at top,
  width 120 mm. Side by side / Stack recompute layout for currently placed images
  (same margins, 8 mm gap, fit inside page without overlap if room; otherwise
  scale down uniformly).
- Export: `ImagePdfWriter` renders one white A4 page and draws each placed image
  bitmap at its mm rect (aspect already matched) at up to 300 DPI-equivalent
  resolution; no watermark; filename `id-card.pdf`; Download → Downloads, Share
  → `cache/share/id-card.pdf` share sheet. Save/Share use the same bytes.
- Memory: images decoded/cropped already capped (~2048 px); crop and export reuse
  bitmaps; recycle on destroy.

### UI implementation details

- XML layouts under `res/layout/` (`activity_home`, `activity_passbook`,
  `activity_id_pdf`, `activity_crop`, `activity_arrange`, plus include layouts for
  form rows, stat cards, tool card); colors/dimens/strings in `res/values/`;
  shape/ripple/vector drawables in `res/drawable/`. Custom views:
  `PassbookPreviewView`, `CropView`, `ArrangeView`.
- Typeface: `res/font` cannot be used with minSdk 24? (it can, but PdfDocument +
  Typeface.createFromAsset is simpler) → `assets/fonts/CourierPrime-Regular.ttf`.
- Icons: framework vector drawables approximating existing line icons (passbook,
  id-card/image, back, download, share, reset, crop, rotate, camera, gallery,
  plus). No third-party icon packs.
- App label `Mtools` unchanged; launcher icon unchanged unless trivial.

### Removing the old WebView path

- Delete `MainActivity.java`, `assets/index.html`, and WebView-specific code. Keep
  `PdfProvider` (extended or replaced by `PdfStore` provider class with same
  authority).
- README updated: Home tools grid, both tools, build instructions unchanged,
  architecture/tool-adding note.

### Version, build and release

- `versionCode = 5`, `versionName = "2.0"`; APK name `Mtools-2.0.apk` in
  `build-apk.sh` and `build.gradle.kts`; release tag `v2.0`, title "Mtools v2.0".
- Same package/application ID and same signing keystore (`mtools-debug.keystore`);
  verify cert matches v1.3. Build with manual script (Gradle workflow artifact
  name remains `Mtools-debug-apk`). Push commit, upload APK to GitHub release,
  verify download URL returns the APK. Local copies to `/sdcard/Mtools-2.0.apk`.

## My calls (builder-settleable; change if needed)

- Tool 2 portrait A4, filenames `id-card.pdf` and `bank-details.pdf`; no
  persistence of form/image state on restart.
- Tool 2 supports 1 or 2 images (not more than 2) and any image type, not only ID
  cards; rotate-90 lives in Crop.
- Side-by-side/Stack/Reset quick actions are included to make arranging easy;
  free drag + corner resize remains the core interaction.
- Watermark applies only to Passbook Maker output.
- No text/form persistence, no camera permission declaration (delegated capture).

## Verification

1. `./scripts/build-apk.sh` succeeds; `aapt dump badging` shows package
   `com.nikhilyadav.passbookmaker`, versionCode 5, versionName 2.0, label Mtools;
   `apksigner verify` passes; no INTERNET permission; APK under ~400 KB.
2. Pure-JVM test for `PassbookLayoutEngine` (small `main` or run via `java`):
   defaults/blank values produce 13 pt, expected 8 rows, `textBottom <= 85 mm`;
   long address triggers shrink and still fits; never exceeds 13 pt or goes below
   6 pt.
3. Tool 1 PDF generated from the same renderer on device or harness: 1 page,
   209.9–210 × 297 mm, 1 image, 8 text lines, visually match v1.3 (flipped,
   right-aligned, watermark 51 mm at 92/43 mm).
4. Tool 2 PDF: 1 page A4, 2 images at expected rects, no clipping/aspect distortion,
   arranges/crops consistent with preview; file `id-card.pdf`.
5. Static checks: no `WebView`/`index.html` references; Home grid built only from
   `ToolRegistry`; back navigation works; Reset/uppercase/nominee defaults behave.
6. Release push + v2.0 release asset downloadable.

Manual on-device checks (install over v1.3) remain for the owner/where an emulator
is available: camera capture, gallery picker, crop handles, drag/resize feel,
share sheet.
