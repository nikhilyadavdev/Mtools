# Mtools v2.0 Native Java Rewrite Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the WebView app with a pure-Java Android app that has a Home tools grid, a native Passbook Maker tool with identical PDF rules, and a native Image-to-A4-PDF tool (2 images, crop, drag/resize arrange).

**Architecture:** Pure Android framework Java (`Activity` + XML layouts + custom `View`s + `PdfDocument`), no AndroidX or third-party libraries. Pure-Java domain classes (`PassbookLayoutEngine`, `CropMath`, `ArrangeMath`, `ImageMath`, `FileNames`) hold all geometry/layout rules so they run in JVM tests. Shared `BaseToolActivity` handles toolbar/snackbar/PDF save+share; `PdfProvider`/`PdfStore` own cache URIs and Downloads saving.

**Tech Stack:** Java 8, Android framework (minSdk 24, target/compile 34), aapt2/javac/d8 manual build, JVM test main run by `scripts/run-tests.sh`.

**Spec:** `docs/superpowers/specs/2026-12-24-native-java-mtools-design.md`

## Global Constraints

- Pure framework Java only: no AndroidX, Material Components, CameraX, or other external libraries.
- Application ID `com.nikhilyadav.passbookmaker` and signing key `keystore/mtools-debug.keystore` unchanged.
- Manual build must keep working: `ANDROID_JAR=/tmp/opencode/deps/android-34/android.jar D8_JAR=/tmp/opencode/deps/r8-9.6.3.jar ./scripts/build-apk.sh`.
- minSdk 24, target/compile 34, Java 8, portrait only.
- No `INTERNET` or `CAMERA` permission. Keep `WRITE_EXTERNAL_STORAGE` with `maxSdkVersion="28"`.
- No WebView and no `assets/index.html` in the final app.
- Version at release: `versionCode = 5`, `versionName = "2.0"`, APK `dist/Mtools-2.0.apk`, release tag `v2.0`.
- Passbook constants must match the spec/HTML exactly: page 210×297 mm, top 15, right 15, left 55, bottom 15, limit 85 mm from top, base 13 pt, min 6 pt, shrink 0.5 pt, label width 14, gap `" : "`, indent 17 spaces, line height 1.35, char width `0.6*size*25.4/72`, text colour `#3F3F3F`, watermark width 51 mm at centre (92 mm, 43 mm from top), rotated 180°, opacity 0.09, grayscale.
- Tool 2: max two images, portrait A4 one page, min image width 10 mm, aspect always preserved, rectangle always inside the page, output `id-card.pdf`, no watermark.
- Commit after every task with `git -c user.name="Nikhil Yadav" -c user.email="nikhilyadavdev@users.noreply.github.com" commit`.

## Review Focus

Inputs/conditions the spec implies but no happy-path test covers, most likely to bite first; each is pinned by a test in the owning task below.

1. **Very long address or one unbroken word** — engine must shrink toward 6 pt, never exceed 13 pt, and terminate safely (Task 1: `longAddressShrinksAndStaysWithin85mm`, `extremeInputStopsAt6pt`).
2. **Crop dragged past an image edge / collapsed to zero** — crop stays within 0..1, keeps opposite corner and a minimum side (Task 1: `cropMoveClampsAndResizeKeepsOppositeCorner`).
3. **Image dragged or resized off the A4 page** — position/size clamp inside 210×297, min width 10 mm, aspect preserved (Task 1: `arrangeLayoutsInsidePage`, `arrangeResizePreservesAspectAndBounds`).
4. **Huge gallery photo (e.g. 4000×3000)** — decode sampling must cap the longest side near 2048 and EXIF rotation must be applied before crop/arrange (Task 1 `imageSampleSizeCapsMaxDimension`; Task 5 static/manual EXIF step).
5. **Camera/share content URI** — camera writes through a writable `media` URI, share reads a `share` URI with correct MIME and grant flag, no CAMERA permission (Task 1 `fileNamesSanitizeAndMime`; Task 2 provider/static checks; Task 9 manifest checks).

---
## File Structure

```
app/src/main/java/com/nikhilyadav/passbookmaker/
  HomeActivity.java              Home tools grid
  BaseToolActivity.java          shared toolbar, snackbar, save/share PDF helpers
  ToolSpec.java                  tool registry entry
  ToolRegistry.java              ordered list -> add new tool here
  PdfProvider.java               modified: share + media cache URIs
  passbook/
    PassbookActivity.java        Details/Preview tabs, form, export actions
    PassbookFormModel.java       pure Java defaults + normalize
    PassbookLayout.java          pure Java layout result
    PassbookLayoutEngine.java    pure Java layout math
    PassbookPageRenderer.java    shared Canvas renderer (preview + PDF)
    PassbookPreviewView.java     custom preview View
    PassbookPdfWriter.java       PdfDocument -> byte[]
  idpdf/
    IdPdfActivity.java           two image slots, gallery/camera
    CropMath.java, CropRect.java pure Java crop rect operations
    CropView.java, CropActivity.java  crop UI
    PlacedImage.java, ArrangeMath.java pure Java arrange geometry
    ArrangeView.java, ArrangeActivity.java arrange UI + export actions
    ImageMath.java               pure Java sample size helper
    ImageUtils.java              decode/EXIF/crop/rotate/temp files
    ImagePdfWriter.java          PdfDocument -> byte[]
  util/
    A4.java                      A4 constants
    FileNames.java               pure Java file name + MIME helpers
    PdfStore.java                provider/share/Downloads helpers
app/src/main/assets/fonts/CourierPrime-Regular.ttf
app/src/main/assets/baroda_watermark.webp
app/src/main/res/layout/activity_home.xml, item_tool_card.xml, view_toolbar.xml,
  activity_passbook.xml, activity_id_pdf.xml, activity_crop.xml, activity_arrange.xml
app/src/main/res/values/colors.xml, dimens.xml, strings.xml, styles.xml
app/src/main/res/drawable/*.xml      gradient/card/button/input/chip/vector icons
tests/java/com/nikhilyadav/passbookmaker/AllTests.java
scripts/run-tests.sh
```

Order note: Task 2 adds minimal stub `PassbookActivity` and `IdPdfActivity` so Home compiles and launches early; Tasks 3–4 and 5–8 replace those files completely.

---
### Task 1: Pure-Java domain core, tests and assets

**Files:**
- Create: `app/src/main/java/com/nikhilyadav/passbookmaker/util/A4.java`
- Create: `app/src/main/java/com/nikhilyadav/passbookmaker/util/FileNames.java`
- Create: `app/src/main/java/com/nikhilyadav/passbookmaker/passbook/PassbookFormModel.java`
- Create: `app/src/main/java/com/nikhilyadav/passbookmaker/passbook/PassbookLayout.java`
- Create: `app/src/main/java/com/nikhilyadav/passbookmaker/passbook/PassbookLayoutEngine.java`
- Create: `app/src/main/java/com/nikhilyadav/passbookmaker/idpdf/CropRect.java`
- Create: `app/src/main/java/com/nikhilyadav/passbookmaker/idpdf/CropMath.java`
- Create: `app/src/main/java/com/nikhilyadav/passbookmaker/idpdf/PlacedImage.java`
- Create: `app/src/main/java/com/nikhilyadav/passbookmaker/idpdf/ArrangeMath.java`
- Create: `app/src/main/java/com/nikhilyadav/passbookmaker/idpdf/ImageMath.java`
- Create: `tests/java/com/nikhilyadav/passbookmaker/AllTests.java`
- Create: `scripts/run-tests.sh`
- Create: `app/src/main/assets/fonts/CourierPrime-Regular.ttf` (extracted from `/root/bank-details.html`)
- Create: `app/src/main/assets/baroda_watermark.webp` (extracted from `/root/bank-details.html`)

**Interfaces:**
- `A4`: `float WIDTH_MM=210f, HEIGHT_MM=297f, MM_PER_PT=25.4f/72f, PT_PER_MM=72f/25.4f, WIDTH_PT=595.28f, HEIGHT_PT=841.89f`.
- `FileNames.mimeFor(String name) -> String`; `FileNames.safePdfName(String name, String fallback) -> String` (replace `[^A-Za-z0-9._-]` with `_`, append `.pdf` if missing).
- `PassbookFormModel.defaultValues() -> LinkedHashMap<String,String>` keys in order `cif, acct, ifsc, holder, occ, addr, nom, micr`; `normalize(String) -> String` (trim, collapse `[\r\n\t ]+` to one space, uppercase `Locale.ROOT`).
- `PassbookLayout`: public final fields `List<String> rows`, `float fontSizePt, lineHeightMm, textHeightMm, textBottomMm, usedWidthMm, freeHeightMm, rightEdgeMm`; `boolean insideLimit`; method `float rowBaselineFromTopMm(int index)`.
- `PassbookLayoutEngine.compute(Map<String,String> values) -> PassbookLayout`, `wrapWords(String text, int width) -> List<String>`, `buildRows(Map<String,String> values, int valueChars) -> List<String>`.
- `CropRect` public float fields `left, top, right, bottom` (normalised 0..1); `static CropRect full()`.
- `CropMath`: corner ints `TL=0, TR=1, BL=2, BR=3`; `move(CropRect r, float dx, float dy, float minSide) -> CropRect`; `resizeCorner(CropRect r, int corner, float nx, float ny, float minSide) -> CropRect` (callee may mutate/return new; always clamped 0..1, min side `minSide`, opposite corner fixed).
- `PlacedImage`: `final String path`, `final float aspect` (>0), mutable `float xMm, yMm, wMm, hMm`; constructor `(String path, float aspect, float wMm)` sets `hMm = wMm / aspect`; `void setWidth(float w)` updates `hMm`.
- `ArrangeMath`: constants `PAGE_W=210, PAGE_H=297, MIN_W=10, GAP=8, MARGIN_X=10, MARGIN_TOP=15, TL=0, TR=1, BL=2, BR=3`; `moveTo(PlacedImage p, float x, float y)`; `resizeCorner(PlacedImage p, int corner, float pointerX, float pointerY)` (pointer in page mm, aspect preserved, min width 10, inside page); `reset(List<PlacedImage> images)` (1 image: width 120 centred, top 15; 2 images: side-by-side slots 91 mm wide at x=10 and x=109, y=15, each `w=min(91, 267*aspect)`, centred in its slot); `autoLayout(List<PlacedImage> images, boolean stack)` (non-stack same as reset; stack: total height budget `267 - 8*(n-1)`, width `min(120, perImageHeight*aspect)`, centred, `y` from 15 with 8 mm gap).
- `ImageMath.sampleSizeFor(int w, int h, int maxDim) -> int`: power of two ≥1 so `max(w,h)/sample <= maxDim`.
- Test `AllTests.main` prints `All tests passed (N tests)`; any failure prints message and `System.exit(1)`.

- [ ] **Step 1: Write failing pure-Java tests** in `tests/java/com/nikhilyadav/passbookmaker/AllTests.java` covering:
  - defaults map (8 keys, personal blank, `ifsc=BARB0BUPGBX`, `micr=273454062`, `nom=NO`);
  - `normalize("  ram \\n\\t kumar  ")` equals `"RAM KUMAR"`;
  - default layout: `rows.size()==8`, `fontSizePt==13f`, `insideLimit`, `rows.get(2).equals("IFSC           : BARB0BUPGBX")`, `textHeightMm` 49.566 ±0.05, `textBottomMm` 64.566 ±0.05, `freeHeightMm` 217.434 ±0.05, `usedWidthMm <= 140.01f`;
  - row order: `rightEdgeMm==195f`, `rowBaselineFromTopMm(0) > rowBaselineFromTopMm(7)`, difference ≈ 6.19575 ±0.01;
  - long address (e.g. `"123 LONG SOCIETY ROAD NEAR BIG TEMPLE BEHIND BUS STAND DISTRICT CENTRE "` repeated) → `fontSizePt < 13f`, `fontSizePt >= 6f`, `insideLimit`, `textBottomMm <= 85.01f`;
  - extreme unbroken input (`"A".repeat(600)`) → `fontSizePt == 6f`, rows non-empty (no hang);
  - `FileNames.safePdfName("my id card", "x.pdf")` → `"my_id_card.pdf"`; `mimeFor` for `.PDF/.jpg/.jpeg/.png/unknown`;
  - `CropMath`: move clamps rect `(0.2,0.2,0.8,0.8)` with `dx=0.5,dy=-0.5` to `(0.4,0,1,0.6)`; BR resize keeps TL at `(0,0)`; TL resize crossing BR stops at minSide anchored at BR; all results within 0..1 and `right-left >= minSide`, `bottom-top >= minSide` with `minSide=0.05f`;
  - `ArrangeMath`: 2 images aspect 1.6 reset → widths ≤91, x1>=10, x2>=109, no overlap, `y=15`, inside page; stack inside page with vertical gap ≥8; `moveTo(-50,-50)` → `(0,0)`; `moveTo(500,500)` → `x+w==210`, `y+h==297`; `resizeCorner` BR to `(500,500)` stays inside page and `w/h ≈ 1.6`; resize tiny pointer keeps `w>=10` and aspect;
  - `ImageMath.sampleSizeFor`: `(4000,3000,2048)==2`, `(2048,100,2048)==1`, `(5000,3000,2048)==4`, `(300,200,2048)==1`.
- [ ] **Step 2: Create test script** `scripts/run-tests.sh`:
```bash
#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT="$ROOT/build/tests-classes"; rm -rf "$OUT"; mkdir -p "$OUT"
javac -source 8 -target 8 -Xlint:-options -encoding UTF-8 -d "$OUT" \
  "$ROOT/app/src/main/java/com/nikhilyadav/passbookmaker/util/A4.java" \
  "$ROOT/app/src/main/java/com/nikhilyadav/passbookmaker/util/FileNames.java" \
  "$ROOT/app/src/main/java/com/nikhilyadav/passbookmaker/passbook/PassbookFormModel.java" \
  "$ROOT/app/src/main/java/com/nikhilyadav/passbookmaker/passbook/PassbookLayout.java" \
  "$ROOT/app/src/main/java/com/nikhilyadav/passbookmaker/passbook/PassbookLayoutEngine.java" \
  "$ROOT/app/src/main/java/com/nikhilyadav/passbookmaker/idpdf/CropRect.java" \
  "$ROOT/app/src/main/java/com/nikhilyadav/passbookmaker/idpdf/CropMath.java" \
  "$ROOT/app/src/main/java/com/nikhilyadav/passbookmaker/idpdf/PlacedImage.java" \
  "$ROOT/app/src/main/java/com/nikhilyadav/passbookmaker/idpdf/ArrangeMath.java" \
  "$ROOT/app/src/main/java/com/nikhilyadav/passbookmaker/idpdf/ImageMath.java" \
  "$ROOT/tests/java/com/nikhilyadav/passbookmaker/AllTests.java"
java -cp "$OUT" com.nikhilyadav.passbookmaker.AllTests
```
- [ ] **Step 3: Run `bash scripts/run-tests.sh` and confirm it fails** because the domain classes do not exist yet.
- [ ] **Step 4: Implement pure classes** to the Interfaces above. Port `computeLayout`, `wrapWords`, `buildRows` exactly from `/root/bank-details.html` lines 680–790 (remember JS truncates `size = Math.max(MIN_SIZE, +(size - 0.5).toFixed(1))`; Java `size = Math.max(6f, Math.round((size - 0.5f) * 10f) / 10f)`; empty values still produce one row per field; `PassbookLayout.rightEdgeMm = 195f`; `rowBaselineFromTopMm(i) = TOP + (n-1-i)*lineHeightMm + (((1.35f*fontSizePt - 0.786f*fontSizePt)/2f + 0.629f*fontSizePt) * A4.MM_PER_PT)`).
- [ ] **Step 5: Extract assets** with a one-off Python command:
  - font: regex `data:font/ttf;base64,([A-Za-z0-9+/=]+)` from `/root/bank-details.html` → decode to `app/src/main/assets/fonts/CourierPrime-Regular.ttf`; verify first 4 bytes `00 01 00 00` and size > 100 KB.
  - watermark: regex `data:image/webp;base64,([A-Za-z0-9+/=]+)` from the `.watermark img` tag in `/root/bank-details.html` (first match after line 600) → decode to `app/src/main/assets/baroda_watermark.webp`; verify starts with `RIFF` + `WEBP` and decodes to 520×509 via a browser image or header check (update `WM_W/WM_H` only if actual size differs; keep aspect).
- [ ] **Step 6: Run `bash scripts/run-tests.sh`** → Expected: `All tests passed (…)`.
- [ ] **Step 7: Commit** all files.

---
### Task 2: Native shell, shared resources, provider and Home tools grid

**Files:**
- Create: `HomeActivity.java`, `BaseToolActivity.java`, `ToolSpec.java`, `ToolRegistry.java`, `util/PdfStore.java`
- Modify: `PdfProvider.java`
- Create stubs: `passbook/PassbookActivity.java`, `idpdf/IdPdfActivity.java` (one-line placeholder screen using `BaseToolActivity`)
- Create: `res/layout/activity_home.xml`, `res/layout/item_tool_card.xml`, `res/layout/view_toolbar.xml`
- Create: `res/values/colors.xml`, `res/values/dimens.xml`; modify `res/values/strings.xml`, `res/values/styles.xml`
- Create drawables: `bg_appbar.xml` (gradient `#0D47A1 → #1565C0 → #1E88E5`, angle 135), `bg_tool_card.xml`, `bg_icon_blue.xml`, `bg_icon_green.xml`, `ic_passbook.xml`, `ic_idcard.xml`, `ic_chevron.xml`, `ic_back.xml`, `ic_download.xml`, `ic_share.xml` (vector drawables matching mockup paths in `/root/Passbook-maker/docs/mockups/ui-mockups.html`)
- Modify: `AndroidManifest.xml` (HomeActivity launcher; declare PassbookActivity, IdPdfActivity exported=false; remove MainActivity declaration and delete old `MainActivity.java` + `assets/index.html`)

**Interfaces:**
- `PdfProvider`: `static Uri writeToCache(Context, String name, byte[] data)` → `content://.../share/<safe>`; `static Uri uriForMedia(File file)` → `content://.../media/<name>`; `openFile` resolves `share/<name>` read-only, `media/<name>` read-write; `getType` uses `FileNames.mimeFor`; `query` returns DISPLAY_NAME/SIZE for both dirs; files live in `cacheDir/share` and `cacheDir/media`.
- `PdfStore`: `static Uri writePdfToCache(Context, String name, byte[] data) throws Exception`; `static File newMediaFile(Context, String ext) throws Exception` (creates `cacheDir/media/<uuid>.<ext>`); `static Uri sharePdf(Context, String name, byte[] data) throws Exception`; `static void savePdfToDownloads(Context, String name, byte[] data) throws Exception` (same MediaStore API 29+ / external files API 24–28 logic currently in `MainActivity`, returns printed path not needed); `static String downloadsPathLabel(String safeName)` → `"Downloads/" + name` for toast.
- `ToolSpec`: constructor `(String id, String title, String subtitle, int iconRes, int accentRes, Class<? extends Activity> target)`; getters `id()`, `title()`, `subtitle()`, `iconRes()`, `accentRes()`, `target()`.
- `ToolRegistry.tools() -> List<ToolSpec>` returns Passbook Maker then Image to A4 PDF, in that order, using the resource ids present.
- `BaseToolActivity extends Activity`: `protected void bindToolbar(String title, String subtitle, String badge)` (sets `toolbar_title`, `toolbar_subtitle`, `toolbar_badge`, `toolbar_back` click → `finish()`); `protected void snack(String msg)` (bottom dark rounded overlay on `android.R.id.content`, auto-hides after 2.2 s; cancels previous timer); `protected void savePdf(String name, byte[] pdf)` (try `PdfStore.savePdfToDownloads`, snack `"PDF saved: Downloads/<name>"`, catch → snack `"Save failed: " + msg`); `protected void sharePdf(String name, byte[] pdf)` (write cache, `ACTION_SEND` `application/pdf` + `EXTRA_STREAM` + `ClipData` + `FLAG_GRANT_READ_URI_PERMISSION` + chooser `"Share PDF"`, catch → snack `"Share failed: " + msg`); `protected void toast(String msg)`.

- [ ] **Step 1: Create resources.** `colors.xml`: primary `#1565C0`, primary_dark `#0D47A1`, primary_light `#1E88E5`, primary_tint `#E7F1FF`, bg `#F3F6FB`, surface `#FFFFFF`, text `#17212E`, muted `#66758A`, outline `#D5DEEA`, green `#2E7D32`, green_tint `#E9F7EC`, orange `#C85A00`, orange_tint `#FFF4E6`, red `#C62828`. `strings.xml`: keep `app_name` `Mtools`, add tool titles/subtitles/button labels from mockup/spec. `view_toolbar.xml`: gradient header with back `ImageButton` (`toolbar_back`), `toolbar_title`, `toolbar_subtitle`, `toolbar_badge` TextView. `activity_home.xml`: gradient appbar (brand icon, Mtools, "Sab tools ek jagah", badge "v2.0"), ScrollView → title "Tools", subtitle, `GridLayout` `tools_grid` (2 columns), footer. `item_tool_card.xml`: white rounded card with icon tile, title, subtitle, "Kholein →".
- [ ] **Step 2: Implement `ToolSpec`, `ToolRegistry`, `HomeActivity`** (inflate one card per `ToolSpec`, click starts `target()`), and stub `PassbookActivity`/`IdPdfActivity` (setContentView a TextView "Passbook Maker" / "Image to A4 PDF" with bindToolbar; each layout can be a simple `LinearLayout` with `view_toolbar` include created inline in Java for now).
- [ ] **Step 3: Implement `BaseToolActivity` and `PdfStore`, update `PdfProvider`** to the Interfaces above. Keep provider authority `com.nikhilyadav.passbookmaker.files`, `exported="false"`, `grantUriPermissions="true"`.
- [ ] **Step 4: Update manifest** and delete old `MainActivity.java` and `assets/index.html`.
- [ ] **Step 5: Verify**:
  - `bash scripts/run-tests.sh` → pass.
  - Build: `cd /root/Passbook-maker && ANDROID_JAR=/tmp/opencode/deps/android-34/android.jar D8_JAR=/tmp/opencode/deps/r8-9.6.3.jar ./scripts/build-apk.sh` → `Verifies` + `APK built`.
  - `aapt dump badging dist/Mtools-1.3.apk | grep -E "launchable-activity|package:"` → launchable activity `.HomeActivity`, package `com.nikhilyadav.passbookmaker`.
  - `aapt dump permissions dist/Mtools-1.3.apk` → only `android.permission.WRITE_EXTERNAL_STORAGE` (maxSdkVersion 28 via xmltree check); no INTERNET/CAMERA.
  - `grep -rn "WebView\|index.html" app/src/main --include=*.java --include=*.xml` → no matches.
- [ ] **Step 6: Commit**.

---
### Task 3: Passbook Maker UI, preview, renderer

**Files:**
- Create: `res/layout/activity_passbook.xml`
- Create: `res/layout/view_stat_card.xml` (or four stat cards inline in passbook layout; use inline TextViews with ids `stat_height`, `stat_bottom`, `stat_remaining`, `stat_font`, `stat_*_sub`)
- Create: `passbook/PassbookPageRenderer.java`, `passbook/PassbookPreviewView.java`
- Replace: `passbook/PassbookActivity.java` (full)
- Create drawables: `bg_intro_icon.xml`, `bg_card.xml`, `bg_input.xml`, `bg_chip.xml`, `bg_chip_green.xml`, `bg_chip_orange.xml`, `bg_btn_primary.xml`, `bg_btn_share.xml`, `bg_segmented.xml`, `bg_seg_on.xml`, `bg_nav_active.xml`, `bg_snackbar.xml`, `bg_stat_card.xml`, `bg_size_pill.xml`, `bg_preview_card.xml`, `dot_red.xml`, `dot_green.xml`, `dot_orange.xml`, `ic_reset.xml`, `ic_preview.xml`, `ic_details.xml`, `ic_info.xml`, `ic_edit.xml` (reuse existing vector icons where identical)
- Modify: `res/values/strings.xml` (labels/notes/chips), `AndroidManifest.xml` (PassbookActivity already declared)

**Interfaces:**
- `PassbookPageRenderer` constants `float WM_WIDTH_MM=51f, WM_CENTER_X_MM=92f, WM_CENTER_Y_MM=43f, WM_ALPHA=0.09f`; `static Bitmap loadWatermark(Context ctx)` (decode `assets/baroda_watermark.webp`, return null safely on failure), `static Typeface loadTypeface(Context ctx)` (`Typeface.createFromAsset(ctx.getAssets(), "fonts/CourierPrime-Regular.ttf")`, fallback `Typeface.MONOSPACE`), `static void draw(Canvas canvas, PassbookLayout layout, Paint textPaint, Bitmap watermark, Typeface mono, boolean guides)` — **canvas already scaled so 1 unit = 1 mm, origin at page top-left**.
  - Watermark: Paint alpha `Math.round(0.09f*255)=23`, `ColorMatrixColorFilter` with `new ColorMatrix().setSaturation(0f)`, ANTIALIAS filter; `canvas.save(); canvas.translate(92f, 43f); canvas.rotate(180f); float w=51f, h=w*watermark.getHeight()/watermark.getWidth(); RectF dst = new RectF(-w/2f,-h/2f,w/2f,h/2f); canvas.drawBitmap(watermark, null, dst, wmPaint); canvas.restore();`.
  - Text: `textPaint.setTypeface(mono); textPaint.setTextSize(layout.fontSizePt * A4.MM_PER_PT); textPaint.setColor(0xFF3F3F3F); textPaint.setTextAlign(Paint.Align.LEFT); textPaint.setAntiAlias(true);` for each row i: `canvas.save(); canvas.translate(layout.rightEdgeMm, layout.rowBaselineFromTopMm(i)); canvas.rotate(180f); canvas.drawText(row, 0, 0, textPaint); canvas.restore();` (row 0 is bottom-most due to engine's reversed baseline formula).
  - Guides when `guides==true`: red 8.5 cm zone (`left=55, top=0, right=195, bottom=85`, stroke `#C62828`, fill `#14C62828` approx, dashed), green text footprint (`left=rightEdge-usedWidthMm, top=15, right=195, bottom=textBottomMm`), orange free space (`top=textBottomMm, left=55, right=195, bottom=282` when `freeHeightMm>3`), plus tiny labels "8.5 cm limit (page top se)" and "Neeche bacha space: X.X cm" using small text size relative to page (e.g. `textSize=2.2f` mm) — labels painted in page-mm space so they scale with preview.
- `PassbookPreviewView extends View`: `void setLayout(PassbookLayout layout)`; measures height from width (`width*297/210`); onDraw fills background transparent, white page rounded/bordered, saves, scales `pxPerMm = width/210f`, calls renderer with `guides=true`; lazily loads watermark/typeface; recycles nothing (keep references).
- `PassbookActivity`: extends `BaseToolActivity`; field ids in layout: inputs `f_cif, f_acct, f_ifsc, f_holder, f_occ, f_addr, f_micr` (`EditText`, singleLine, inputType textCapCharacters, no suggestions), nominee buttons `btn_nom_yes`, `btn_nom_no` + field `nominee = "NO"`, `btn_reset`, tabs `tab_details`, `tab_preview`, panels `panel_details`, `panel_preview`, preview `passbook_preview`, `size_badge`, `stat_height`, `stat_bottom`, `stat_remaining`, `stat_font`, `stat_*_sub`, `free_note`, `gf_tag` (if drawn as TextView; otherwise renderer draws tag), action buttons `btn_pdf`, `btn_share`.
  - `readValues()`: read each EditText, `PassbookFormModel.normalize`, nominee field. Inputs auto-uppercase live preserving selection; normalize on render. `render()`: `PassbookLayout layout = PassbookLayoutEngine.compute(readValues())`; update preview, size badge (`13 pt` or `11.5 pt · auto-fit`), stats: `fmt(layout.textHeightMm) + " cm"`, `fmt(layout.textBottomMm)+" cm"` with sub "8.5 cm limit ke andar"/"8.5 cm se bahar" and green/red colour, remaining `fmt(Math.max(0, 85f-layout.textBottomMm))+" cm"`, font `layout.fontSizePt+" pt"` sub auto-fit/max; free note `"Neeche bacha space (bottom margin tak): " + fmt(layout.freeHeightMm) + " cm"`.
  - Reset restores `PassbookFormModel.defaultValues()`, nominee NO, renders, `snack("Default details restore ho gayi")`.
  - Tab switching toggles panel visibility, active colours/backgrounds, scrolls to top, renders on Preview.
  - `btn_pdf`/`btn_share` onClick call `exportPdf()` (temporary in this task: `snack("PDF export next task")`; replaced in Task 4).
  - Toolbar: `bindToolbar("Passbook Maker", "Account details → A4 PDF", "A4")`.
- Layout: match mockup screens 2–3 — ScrollView content, intro card, section head with Reset, form card with 8 fields, chips row, preview tab with heading/size pill, preview card, legend, 2×2 stats grid, note; fixed bottom action bar (Download PDF primary, Share share-green) and bottom nav (Details/Preview tabs), light `#F3F6FB` background. Preview tab scrollable so all stats/note reachable.

- [ ] **Step 1: Add resources/drawables and `activity_passbook.xml`** per layout description/mockup.
- [ ] **Step 2: Implement `PassbookPageRenderer`, `PassbookPreviewView`, `PassbookActivity`** per Interfaces.
- [ ] **Step 3: Verify**:
  - `bash scripts/run-tests.sh` → pass.
  - Build via manual script → success; `aapt dump badging` still launchable Home.
  - `grep -n "f_cif\|f_micr\|passbook_preview\|btn_pdf\|btn_share\|tab_preview" app/src/main/res/layout/activity_passbook.xml` → ids present.
  - `grep -rn "WebView" app/src/main/java app/src/main/res` → none.
- [ ] **Step 4: Commit**.

---
### Task 4: Passbook PDF writer, Download and Share actions

**Files:**
- Create: `passbook/PassbookPdfWriter.java`
- Modify: `passbook/PassbookActivity.java` (wire export, remove temporary stub message)

**Interfaces:**
- `PassbookPdfWriter.buildPdf(PassbookLayout layout, Bitmap watermark, Typeface mono) -> byte[]`: `PdfDocument doc`; `PageInfo.Builder(595, 842, 1)`; `Page page = doc.startPage(info)`; `Canvas c = page.getCanvas()`; `c.drawColor(Color.WHITE)`; `c.save(); c.scale(72f/25.4f, 72f/25.4f); PassbookPageRenderer.draw(c, layout, new Paint(), watermark, mono, false); c.restore(); doc.finishPage(page);` write to `ByteArrayOutputStream`, `doc.close()`, return bytes. Any exception → `doc.close()` in finally, rethrow/return.
- `PassbookActivity.exportPdf()` computes layout + loads watermark/typeface + calls writer; Download → `savePdf("bank-details.pdf", bytes)`; Share → `sharePdf("bank-details.pdf", bytes)`; errors call `snack("PDF failed: " + msg)`. Guard against empty rows never; reuse layout already computed for preview.

- [ ] **Step 1: Implement `PassbookPdfWriter`** per Interface.
- [ ] **Step 2: Wire `btn_pdf` and `btn_share` in `PassbookActivity`** with separate methods `onDownloadPdf()` and `onSharePdf()`.
- [ ] **Step 3: Verify**:
  - `bash scripts/run-tests.sh` → pass.
  - Build → success. `grep -n "bank-details.pdf" app/src/main/java/com/nikhilyadav/passbookmaker/passbook/PassbookActivity.java` → present for both Download and Share.
  - Static: `grep -n "PassbookPageRenderer.draw" app/src/main/java/com/nikhilyadav/passbookmaker/passbook/PassbookPdfWriter.java` → `guides=false` call present.
  - If a device/emulator is available, generate PDF and verify 1 page A4, 8 rows, watermark present; otherwise record as pending manual check in commit message.
- [ ] **Step 4: Commit**.

---
### Task 5: Image tool slots, image decode pipeline and Crop stub

**Files:**
- Create: `res/layout/activity_id_pdf.xml`
- Create: `idpdf/ImageUtils.java`
- Replace: `idpdf/IdPdfActivity.java`
- Create stub: `idpdf/CropActivity.java` + declare in manifest (returns RESULT_OK with unchanged path in this task; replaced in Task 6)
- Create drawable: `bg_image_slot.xml`, `bg_empty_slot.xml`, `ic_gallery.xml`, `ic_camera.xml`, `ic_crop.xml`, `ic_remove.xml`, `ic_add.xml`
- Modify: `res/values/strings.xml` (Tool 2 labels)

**Interfaces:**
- `ImageUtils`:
  - `static Bitmap decodeUri(Context ctx, Uri uri, int maxDim) throws IOException`: first pass `inJustDecodeBounds=true`, `sampleSize = ImageMath.sampleSizeFor(outW, outH, maxDim)`, decode with `inSampleSize`; read EXIF via fresh `InputStream` + `new android.media.ExifInterface(in)`; apply orientation (1 normal, 2 flipH, 3 rotate 180, 4 flipV, 5 transpose, 6 rotate 90, 7 transverse, 8 rotate 270; use `Matrix` and `Bitmap.createBitmap`; recycle old when changed).
  - `static Bitmap decodeFile(String path, int maxDim) throws IOException`: EXIF-corrected decode for camera file (camera file is JPEG under cacheDir/media).
  - `static Bitmap rotateClockwise(Bitmap src)`: 90° clockwise matrix; recycle src if new bitmap created.
  - `static Bitmap crop(Bitmap src, CropRect r)`: pixel rect `round(left*w)..round(right*w)`, clamp 1..w etc; `Bitmap.createBitmap`; caller recycles source as appropriate.
  - `static String saveTempPng(Context ctx, Bitmap bmp, String namePrefix) throws IOException`: `cacheDir/idpdf/<prefix>_<uuid>.png`, compress PNG, recycle bmp? No — caller decides; return absolute path.
  - `static Bitmap loadBitmap(String path)`: `BitmapFactory.decodeFile`.
  - `static void clearSession(Context ctx)`: delete/recreate `cacheDir/idpdf` and `cacheDir/media` contents.
- `IdPdfActivity` extends `BaseToolActivity`:
  - Extras/state: `String[] sourcePath = new String[2]`, `String[] croppedPath = new String[2]`; request codes `REQ_GALLERY_1=101, REQ_GALLERY_2=102, REQ_CAMERA_1=103, REQ_CAMERA_2=104, REQ_CROP=105`; intent extras `EXTRA_SOURCE_PATH`, `EXTRA_SLOT`.
  - `onCreate`: if `savedInstanceState == null` call `ImageUtils.clearSession(this)`; inflate `activity_id_pdf`; `bindToolbar("Image to A4 PDF", "2 images → crop → arrange → PDF", "A4")`; wire slot 1/2 buttons: `btn_slot1_gallery`, `btn_slot1_camera`, `btn_slot1_crop`, `btn_slot1_replace`, `btn_slot1_remove` (and slot2 equivalents); `btn_arrange` disabled until any `croppedPath != null`.
  - Gallery: `Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*")` with `putExtra(Intent.EXTRA_ALLOW_MULTIPLE, false)`, requestCode slot. On result: `ImageUtils.decodeUri(this, uri, 2048)` → `saveTempPng(...,"src"+slot)` → delete old source/cropped temp files → `sourcePath[slot]=...; croppedPath[slot]=null` → `openCrop(slot)`. Decode failure → `snack("Image load nahi hui")`.
  - Camera: `File f = PdfStore.newMediaFile(this, "jpg"); Uri out = PdfProvider.uriForMedia(f); Intent take = new Intent(MediaStore.ACTION_IMAGE_CAPTURE); take.putExtra(MediaStore.EXTRA_OUTPUT, out); take.addFlags(FLAG_GRANT_WRITE_URI_PERMISSION|FLAG_GRANT_READ_URI_PERMISSION);` if `resolveActivity(packageManager)==null` → `snack("Camera app nahi mila")`; start for result; on OK decode via `ImageUtils.decodeFile(f.getAbsolutePath(), 2048)` and same crop flow; on cancel ignore.
  - `openCrop(int slot)`: `Intent(CropActivity.class).putExtra(EXTRA_SOURCE_PATH, sourcePath[slot]).putExtra(EXTRA_SLOT, slot)` startActivityForResult REQ_CROP. On crop result `RESULT_OK`: read returned `EXTRA_CROPPED_PATH` + slot; delete old cropped file; set `croppedPath[slot]`; refresh UI.
  - `refreshSlots()`: for each slot show thumbnail (`ImageView` `slot1_thumb`/`slot2_thumb`, `scaleType=centerCrop`, sampled decode at 512 px) when cropped exists, hide empty placeholder; button visibility: Crop/Replace visible when source exists; Remove visible when cropped exists; slot status text "Ready to arrange" / "Add karein"; `btn_arrange.setEnabled(anyCropped)` and set alpha 1/0.45; update button label to `"Arrange on A4 →"`.
  - `btn_arrange` click: `Intent(ArrangeActivity.class)`? Not yet existing in Task 5 — this task sets snack `"Arrange next task"`; Task 7 wires it.
  - `onDestroy`: if `isFinishing()` call `ImageUtils.clearSession(this)`.
- Layout matches mockup screen 4: toolbar, two slot cards with fixed ids listed above, hint text, bottom action bar with `btn_arrange`.

- [ ] **Step 1: Add layout/drawables and strings.**
- [ ] **Step 2: Implement `ImageUtils`** per Interface, including all 8 EXIF orientations. Use `android.media.ExifInterface(InputStream)` (API 24+).
- [ ] **Step 3: Implement `IdPdfActivity` and stub `CropActivity`** (in stub: read `EXTRA_SOURCE_PATH`, setResult RESULT_OK with `EXTRA_CROPPED_PATH` = source path, finish; also declare CropActivity in manifest `exported="false"`).
- [ ] **Step 4: Verify**: `bash scripts/run-tests.sh` pass; manual build pass; `aapt dump permissions` still no CAMERA/INTERNET; `aapt dump xmltree dist/Mtools-1.3.apk AndroidManifest.xml | grep -A2 "CropActivity"` shows declared; layout id grep for slot ids. Commit.

---
### Task 6: Crop tool

**Files:**
- Replace: `idpdf/CropActivity.java`
- Create: `idpdf/CropView.java`, `res/layout/activity_crop.xml` (drawables `bg_crop_toolbar.xml`, `bg_crop_btn.xml` if needed)
- Modify: `idpdf/IdPdfActivity.java` (returned path key handling only if needed; crop contract unchanged)

**Interfaces:**
- `CropView extends View`:
  - `void setBitmap(Bitmap bmp)`; `CropRect getCropRect()`; `void resetCrop()`; `void rotateClockwise()`; `Bitmap getBitmap()`.
  - Displays bitmap `contain`-fitted inside view; normalized crop drawn inside displayed image rect; touch: down picks corner handle if within 24 dp of a crop corner, else inside crop → move, else start new? Keep spec: drag inside to move, corner handles resize; touch outside crop does nothing; `MotionEvent` maps to normalised image coords `(x-imgLeft)/imgW`, `(y-imgTop)/imgH`; MOVE calls `CropMath.resizeCorner(current, corner, nx, ny, MIN_SIDE)` or `CropMath.move(current, dx, dy, MIN_SIDE)` with previous pointer delta normalized; `MIN_SIDE=0.05f`. Draw: dark scrim outside crop (four rects or clip), white 2 dp border, 1 dp grid lines at thirds, 4 white rounded square handles ~12 dp. Rotate calls `ImageUtils.rotateClockwise` and resets crop full; `onMeasure` uses available size.
- `CropActivity extends Activity`:
  - Extras `EXTRA_SOURCE_PATH`, `EXTRA_SLOT`; result extras `EXTRA_CROPPED_PATH`, `EXTRA_SLOT` (constants shared with IdPdfActivity public static final).
  - Layout: toolbar with back arrow, title "Crop Image", subtitle "Drag crop · corner se resize", badge "1 / 2" (slot+1); `CropView` fills middle; bottom four buttons: Cancel (`btn_cancel`), Rotate (`btn_rotate`, label "Rotate"), Reset (`btn_reset_crop`), Done (`btn_crop_done` primary).
  - `onCreate`: load `sourcePath`, `setBitmap`; decode failure → toast/snack then cancel; Cancel/back → `setResult(RESULT_CANCELED); finish()`.
  - Done: `Bitmap cropped = ImageUtils.crop(bitmap, cropView.getCropRect())`; `String path = ImageUtils.saveTempPng(this, cropped, "crop" + slot)`; recycle cropped; setResult RESULT_OK with path + slot; finish. On error toast + cancel.
- `IdPdfActivity`: delete old cropped file before replacing; crop result path stored in `croppedPath[slot]`, refresh slots.

- [ ] **Step 1: Implement `CropView`** per Interface.
- [ ] **Step 2: Implement `activity_crop.xml` and `CropActivity`** per Interface; ensure `ImageUtils.clearSession` does not delete temp crop before returning (it is called only on IdPdf finish).
- [ ] **Step 3: Verify**: tests pass; build pass; `grep -n "getCropRect\|resizeCorner\|saveTempPng" app/src/main/java/.../CropActivity.java` present; static check no `androidx`. Commit.

---
### Task 7: Arrange on A4 screen

**Files:**
- Create: `idpdf/ArrangeView.java`, `idpdf/ArrangeActivity.java`, `res/layout/activity_arrange.xml`
- Create drawables: `bg_quick_btn.xml`, `bg_size_chip.xml` (or draw chip in view)
- Modify: `idpdf/IdPdfActivity.java` (`btn_arrange` starts ArrangeActivity with cropped paths)
- Modify: `AndroidManifest.xml` (declare `ArrangeActivity` exported=false)

**Interfaces:**
- `ArrangeView extends View`:
  - `void setContent(List<PlacedImage> items, List<Bitmap> bitmaps)`; `void notifyContentChanged()`; `void setOnSelectionListener(Runnable listener)` (called when selection/size changes, optional); `int getSelectedIndex()`.
  - View area fits A4 page with margins (letterbox); map mm↔px via page rect. Draw: page background shadow/white; clip to page rect; for each item draw bitmap into `RectF(x,y,x+w,y+h)` with `Paint.FILTER_BITMAP_FLAG`; selected item gets blue 1.5 dp border and 4 white/blue corner handles (12 dp squares) at its corners; size chip `"%.0f × %.0f mm"` drawn (dark blue rounded rect with white text) just below selected rect (or above if no room) — clamp within view.
  - Touch: ACTION_DOWN in page coordinates(mm); if an item is selected and pointer within handle hit radius (~8 mm) → start resize that corner; else topmost item containing point → select + start move with offset; else deselect. ACTION_MOVE: move → `ArrangeMath.moveTo(item, startX + dxMm, startY + dyMm)`; resize → `ArrangeMath.resizeCorner(item, corner, pointerX, pointerY)`; notify listener; invalidate. ACTION_UP/CANCEL stop drag. Use `getParent().requestDisallowInterceptTouchEvent(true)` while dragging.
  - Selected handle hit test uses item corners for selected item; resize uses nearest corner when pointer down within 8 mm (in view px convert threshold relative to mm scale, e.g. `8f * pxPerMm`? use 10 mm threshold in page units or 24 dp in px converted to mm).
- `ArrangeActivity extends BaseToolActivity`:
  - Extras `EXTRA_FRONT_PATH`, `EXTRA_BACK_PATH` (either may be null); state `List<PlacedImage> items`, `List<Bitmap> bitmaps`.
  - `onCreate`: inflate layout; `bindToolbar("Arrange on A4", "Drag to move · corner se resize", "1 page")`; load each non-null path with `ImageUtils.loadBitmap`; create `PlacedImage(path, (float)bmp.getWidth()/bmp.getHeight(), 50f)`; call `ArrangeMath.reset(items)`; `arrangeView.setContent(items, bitmaps)`; wire `btn_side_by_side` → `ArrangeMath.autoLayout(items,false); arrangeView.notifyContentChanged()`, `btn_stack` → `autoLayout(items,true)`, `btn_arrange_reset` → `reset(items)`. Bottom `btn_pdf` → `ImagePdfWriter` (Task 8; temporary snack here), `btn_share` → Task 8. Back finishes returning to IdPdfActivity (state preserved).
  - Touch list `bitmaps` must stay aligned with `items` order; skip null path entries when building both lists.
- `IdPdfActivity`: `btn_arrange` click → `Intent(ArrangeActivity.class).putExtra(EXTRA_FRONT_PATH, croppedPath[0]).putExtra(EXTRA_BACK_PATH, croppedPath[1])`, startActivity (no result needed); enabled when either cropped path exists.
- Layout `activity_arrange.xml`: toolbar; quick row (`btn_side_by_side`, `btn_stack`, `btn_arrange_reset`) with equal weights; `ArrangeView` `arrange_view` weight 1; bottom action bar `btn_pdf` (Download PDF) and `btn_share` (Share) matching mockup screen 6.

- [ ] **Step 1: Implement `ArrangeView`**, including handle hit testing, drag/resize through `ArrangeMath`, selection and size chip.
- [ ] **Step 2: Implement layout + `ArrangeActivity` + manifest entry + wire `IdPdfActivity.btn_arrange`.**
- [ ] **Step 3: Verify**: tests pass; build pass; `aapt dump xmltree ... | grep -A2 ArrangeActivity`; static `grep -n "ArrangeMath.moveTo\|ArrangeMath.resizeCorner" ArrangeView.java`; no `androidx` refs. Commit.

---
### Task 8: Image PDF writer, Download/Share and temp cleanup

**Files:**
- Create: `idpdf/ImagePdfWriter.java`
- Modify: `idpdf/ArrangeActivity.java` (wire export)
- Modify: `idpdf/IdPdfActivity.java` (cleanup/new session finalization)

**Interfaces:**
- `ImagePdfWriter.buildPdf(List<PlacedImage> items, List<Bitmap> bitmaps) -> byte[]`: `PdfDocument`; `PageInfo.Builder(595, 842, 1)`; page canvas white; `scale(72f/25.4f)`; for each item draw bitmap into `RectF(item.xMm, item.yMm, item.xMm+item.wMm, item.yMm+item.hMm)` with `Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG)`; clip to `RectF(0,0,A4.WIDTH_MM,A4.HEIGHT_MM)`; finish/close/write bytes. No watermark.
- `ArrangeActivity.onDownloadPdf()`: build bytes; `savePdf("id-card.pdf", bytes)`; `onSharePdf()`: build bytes; `sharePdf("id-card.pdf", bytes)`. Errors → `snack("PDF failed: " + msg)`. Compute PDF once per click using current `items` and `bitmaps` order.
- `IdPdfActivity`: `onCreate(null)` clears session; `onDestroy` if finishing clear session; after crop/arrange returns, files remain until tool exits. Delete superseded source/crop files when replacing an image.

- [ ] **Step 1: Implement `ImagePdfWriter`** per Interface.
- [ ] **Step 2: Wire `btn_pdf`/`btn_share` in `ArrangeActivity`**, add error handling and disable/re-enable buttons if needed.
- [ ] **Step 3: Verify**: tests pass; build pass; `grep -n "id-card.pdf" ArrangeActivity.java`; `grep -n "drawBitmap" ImagePdfWriter.java`; `grep -n "clearSession" IdPdfActivity.java`; ensure writer never draws watermark. Commit.

---
### Task 9: Cleanup, version bump, docs, full verification, GitHub release v2.0

**Files:**
- Modify: `app/build.gradle.kts` (`versionCode = 5`, `versionName = "2.0"`)
- Modify: `scripts/build-apk.sh` (`VERSION_NAME="2.0"`, `VERSION_CODE="5"`; keep `APK_NAME="Mtools-${VERSION_NAME}.apk"`)
- Modify: `README.md` (Home tools grid, both tools, native Java architecture, adding a tool, tests command, unchanged manual build; keep Hinglish style; remove WebView mentions)
- Delete if any remained: `MainActivity.java`, `app/src/main/assets/index.html`
- Create/update: local release copy `/sdcard/Mtools-2.0.apk`

- [ ] **Step 1: Bump version** in both files; keep package ID `com.nikhilyadav.passbookmaker`.
- [ ] **Step 2: Update README** with: Home grid + screens, Tool 1 rules (same constants and watermark), Tool 2 flow (`Image to A4 PDF`: 2 slots, crop/rotate, arrange drag/resize, Side by side/Stack/Reset, `id-card.pdf`), offline/no permissions note, project structure, manual build + test commands, "Naya tool kaise add karein" (new Activity + icon + one `ToolSpec` entry in `ToolRegistry`).
- [ ] **Step 3: Final verification commands**:
  - `bash scripts/run-tests.sh` → `All tests passed`.
  - `ANDROID_JAR=/tmp/opencode/deps/android-34/android.jar D8_JAR=/tmp/opencode/deps/r8-9.6.3.jar ./scripts/build-apk.sh` → `Verifies`, `APK built: .../dist/Mtools-2.0.apk`.
  - `aapt dump badging dist/Mtools-2.0.apk | head -8` → `package: name='com.nikhilyadav.passbookmaker' versionCode='5' versionName='2.0'`, `application-label:'Mtools'`, launchable-activity `.HomeActivity`.
  - `aapt dump permissions dist/Mtools-2.0.apk` → no `INTERNET`, no `CAMERA`; only `WRITE_EXTERNAL_STORAGE` maxSdk 28.
  - `apksigner verify --print-certs dist/Mtools-2.0.apk | grep -E "SHA-256|DN"` → DN `CN=Android Debug, O=Android, C=US`, SHA-256 starts `b098a9b8...` (same key as v1.3).
  - `unzip -l dist/Mtools-2.0.apk | grep -E "assets/|classes.dex"` → `assets/fonts/CourierPrime-Regular.ttf`, `assets/baroda_watermark.webp`, no `index.html`.
  - `grep -rn "WebView\|index.html\|androidx\|com.google.android.material" app/src/main app/build.gradle.kts` → no matches.
  - APK size under 400 KB (`ls -l dist/Mtools-2.0.apk`).
  - If device/emulator available: install over v1.3, verify upgrade, run both tools, inspect generated PDFs (`bank-details.pdf`: 1 page A4, 8 lines, watermark; `id-card.pdf`: 1 page A4, positions match arrange preview, crop applied). If no device, note these as pending manual checks in commit/release notes.
- [ ] **Step 4: Commit** everything (do not commit `build/`, `dist/` unless already tracked — check `.gitignore`; dist APK is release asset, not git).
- [ ] **Step 5: Release**: check GitHub auth (`gh auth status` or token available). If authenticated: push `main` to `https://github.com/nikhilyadavdev/Mtools.git`; create release tag `v2.0` titled `Mtools v2.0` with notes summarizing native rewrite + both tools + Home grid; upload `dist/Mtools-2.0.apk`; verify `curl -sIL https://github.com/nikhilyadavdev/Mtools/releases/download/v2.0/Mtools-2.0.apk` returns 200 and `application/vnd.android.package-archive`. Copy APK to `/sdcard/Mtools-2.0.apk`. If no credentials are available, stop after local commit and tell the owner credentials are needed; do not embed or ask for a token in chat unless owner offers.

---
## Self-review notes

- Spec coverage: Home grid/ToolRegistry (Task 2), Passbook UI/rules/preview (Tasks 1,3), Passbook PDF/download/share (Task 4), Image slots/gallery/camera (Task 5), Crop (Task 6), Arrange + quick actions (Task 7), Image PDF export/share/cleanup (Task 8), WebView removal/version/docs/release (Tasks 2,9). Non-goals untouched (no OCR, no persistence, no extra tools).
- Interfaces use consistent names: `PassbookLayoutEngine.compute`, `PassbookPageRenderer.draw`, `PassbookPdfWriter.buildPdf`, `CropMath.resizeCorner/move`, `ArrangeMath.moveTo/resizeCorner/reset/autoLayout`, `ImagePdfWriter.buildPdf`, `PdfProvider.writeToCache/uriForMedia`, `PdfStore.savePdfToDownloads/sharePdf`.
- Review Focus items are all pinned by Task 1 tests or Task 2/5/9 static checks.
