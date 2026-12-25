# Scan Whiteness Slider Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking. Local builds/tests are forbidden on the user's phone; verification runs in GitHub Actions.

**Goal:** Add a Whiteness slider (0–100, default 55) to the Image to A4 PDF arrange screen that adjusts both images together and drives preview and exported PDF.

**Architecture:** Extend pure-Java `ScanFilter` with a whiteness parameter controlling background-flatten strength, tone points and snap thresholds; pass it through `ScanProcessor`. Add a SeekBar row to `activity_arrange.xml`; `ArrangeActivity` debounces slider changes, rescans both slots on a background thread with a generation guard, disables export while pending, and uses the resulting bitmaps for preview/PDF. Ship v2.3.3.

**Tech Stack:** Android framework Java 8, XML layout, pure-Java JVM tests, GitHub Actions.

**Spec:** `docs/superpowers/specs/2026-12-25-scan-whiteness-slider-design.md`

## Global Constraints

- Package `com.nikhilyadav.passbookmaker`, label `Mtools`, minSdk 24 / target & compileSdk 34, Java 8.
- No AndroidX/Material/third-party libraries, WebView, HTML/PDF libraries; framework `SeekBar` only.
- No local heavy builds/tests/downloads on the phone; all builds/tests/releases in GitHub Actions.
- Preserve Tool 1/Passbook, Tool 2 crop/arrange/Colour mode, and Tool 3/Cash Counter behavior.
- Keep release signing key SHA-256 `31e4dd9f2b85a95969fd7f4848b8fccec4c390ed1d3d1e18481c023f95259418`; never expose tokens.
- Version `2.3.3`, versionCode `14`; asset `Mtools-2.3.3.apk`.

## Review Focus

- Rapid slider drags while a previous scan is running: newest whiteness must win and stale worker results must be recycled, never shown or leaked.
- Both slots filled vs single slot: same whiteness applies to every image; PDF layout/order stays unchanged.
- Whiteness endpoints and out-of-range input (`<0`, `>100`): clamped to 0/100, deterministic grayscale, invalid buffers untouched.
- Switching to Colour while debounce/scan is pending, then back to Scan: no stuck spinner; Colour PDF works; Scan reuses only a scan matching current whiteness.
- Activity destroy during debounce/background scan: pending UI callbacks removed, late results recycled safely, no crash.

---

### Task 1: Pure-Java whiteness filter + tests

**Files:**
- Modify: `app/src/main/java/com/nikhilyadav/passbookmaker/idpdf/ScanFilter.java`
- Modify: `tests/java/com/nikhilyadav/passbookmaker/AllTests.java`

**Interfaces:**
- Produces:
  - `public static final int DEFAULT_WHITENESS = 55;`
  - `public static void grayscaleScan(int[] pixels, int width, int height)` (delegates to `DEFAULT_WHITENESS`)
  - `public static void grayscaleScan(int[] pixels, int width, int height, int whiteness)` (clamps 0..100; invalid input untouched)
- Consumes: existing pixel-density/tone pipeline in `ScanFilter`.

- [ ] **Step 1: Update existing tests and add whiteness tests in `AllTests.java`**

Write failing assertions first:
- Relax gradient test `T2` left-paper assertion from `>= 200` to `>= 190` for default 55 (expected value 199).
- Add `test("id scan filter: whiteness controls paper tone and clamps range", ...)`:
  - Uniform `40×30` tinted paper `0xFFE6DCD2` into four copies.
  - `grayscaleScan(low,w,h,0)` -> red channel in `[180, 230]` (expected 216).
  - `grayscaleScan(mid,w,h,55)` -> `red(mid) > red(low)` (expected 255).
  - `grayscaleScan(high,w,h,100)` -> `red(high) >= 250` (expected 255), grayscale channels equal, alpha `0xFF`.
  - Clamp checks: output at `-20` equals output at `0`; output at `250` equals output at `100` (`Arrays.equals`).
  - Invalid check: `int[] tooShort = {0xFF123456}; grayscaleScan(tooShort, 10, 10, 50);` leaves it untouched.
- Add a dark-scene check that whiteness 0 and 100 both stay plain grayscale when `p90 < 140` (same test or separate).

- [ ] **Step 2: Verify the new test fails before implementation**

Local `javac` is forbidden; validate the algorithm expectations with a Python port of the spec math. Without the 4-arg overload the Java tests cannot compile/run (CI will confirm).

- [ ] **Step 3: Implement whiteness overload in `ScanFilter.java`**

Replace fixed tone constants with per-call values from spec:
`strength=s`, `black=40+15*s`, `white=255-25*s`, `gamma=1.0+0.03*s`,
`t=smoothstep(clamp((s-0.5)/0.5,0,1))`, `whiteSnap=0.985-0.065*t`, `blackSnap=0.02+0.03*s`.
In the pixel loop compute `flat = v*255.0/bg`, `mixed = v + (flat - v)*s`, clamp rounded
mixed to 0..255 and index a 256-entry LUT built with those tone/snap values. Keep dark-scene
early grayscale return and invalid-input guards; clamp whiteness with `Math.max(0, Math.min(100, whiteness))`.

- [ ] **Step 4: Re-verify math and commit after CI**

Run static `git diff --check`; on push, CI `bash scripts/run-tests.sh` must report all tests
passing (existing 42 + new tests) and APK build/release succeed. Commit message:
`feat: add whiteness parameter to grayscale scan filter`.

---

### Task 2: ScanProcessor + Arrange UI and state

**Files:**
- Modify: `app/src/main/java/com/nikhilyadav/passbookmaker/idpdf/ScanProcessor.java`
- Modify: `app/src/main/res/layout/activity_arrange.xml`
- Modify: `app/src/main/res/values/strings.xml`
- Modify: `app/src/main/java/com/nikhilyadav/passbookmaker/idpdf/ArrangeActivity.java`

**Interfaces:**
- Consumes: `ScanFilter.grayscaleScan(int[], int, int, int)`, `ScanFilter.DEFAULT_WHITENESS`.
- Produces:
  - `ScanProcessor.grayscaleScan(Bitmap src, int whiteness)` and 1-arg overload using default.
  - Layout IDs `whiteness_row`, `seek_whiteness`, `tv_whiteness_value`; strings `arrange_whiteness`.

- [ ] **Step 1: Add layout row and strings**

In `activity_arrange.xml`, below Print style row and above `ArrangeView`, add vertical
`whiteness_row` (`visibility="visible"`) containing a horizontal header with label
`@string/arrange_whiteness` (`Whiteness`) and right-aligned `tv_whiteness_value` text `55`,
plus framework `SeekBar` `seek_whiteness` (`max="100"`, `progress="55"`, `contentDescription`).
Style with existing `TextAppearance.Mtools.FieldLabel`, primary tint, compact padding.

- [ ] **Step 2: Add whiteness to ScanProcessor**

Add `grayscaleScan(Bitmap src, int whiteness)` passing whiteness to `ScanFilter`; keep 1-arg
delegating to `ScanFilter.DEFAULT_WHITENESS`. Null/recycled/oversized checks stay unchanged.

- [ ] **Step 3: Wire slider state into ArrangeActivity**

- Fields: `Handler uiHandler = new Handler(Looper.getMainLooper())`, `View whitenessRow`,
  `SeekBar seekWhiteness`, `TextView tvWhitenessValue`, `int whiteness = ScanFilter.DEFAULT_WHITENESS`,
  `int scanWhiteness = -1`, debounce `long` 180 ms and runnable.
- Bind views; `seekWhiteness.setMax(100); setProgress(whiteness);` update label.
- `onProgressChanged(..., fromUser)`: set `whiteness=progress`, update label; if Scan mode call
  `scheduleWhitenessRescan()`: `scanReady=false`, `scanGeneration++`, `scanning=false`,
  `updateActionState()`, remove callbacks, post delayed 180 ms runnable that calls
  `startScanIfNeeded()` only when not destroyed and Scan mode.
- `startScanIfNeeded()`: skip if items empty; if `scanReady && scanWhiteness == whiteness`
  show `scanBitmaps` when Scan mode; if `scanning` just update state; otherwise start worker
  with captured `requestedWhiteness = whiteness`. Worker decodes original via `ImageUtils.loadBitmap`,
  calls `ScanProcessor.grayscaleScan(original, requestedWhiteness)`, stores result; completion on
  UI thread checks `destroyed || generation != scanGeneration` (recycle and return), else updates
  `scanReady=true`, `scanWhiteness=requestedWhiteness`, replaces/recycles `scanBitmaps`, previews
  when Scan; on failure recycles and falls back to Colour with existing snackbar.
- `updateStyleUi()`: show `whitenessRow` only in Scan mode; keep segmented button styling.
- `selectStyle()`: removing pending whiteness callback when leaving Scan; when entering Scan call
  `startScanIfNeeded()` (reuse matching scan or rescan).
- `updateActionState()`: busy when Scan and (`scanning || !scanReady || scanWhiteness != whiteness`);
  spinner visible and Download/Share disabled while busy; Colour mode never blocked.
- `exportPdf()`: Scan mode requires `!scanning && scanReady && scanWhiteness == whiteness`;
  use `scanBitmaps`; Colour uses originals.
- `onDestroy()`: remove whiteness runnable/callbacks, increment generation, existing bitmap cleanup.

- [ ] **Step 4: Static validation and commit**

Parse XML, scan R/id/string refs, run `aapt2 compile --dir app/src/main/res -o /tmp/opencode/mtools-res.zip`,
`git diff --check`. CI push verifies compile/tests/build. Commit:
`feat: add whiteness slider to arrange screen (v2.3.3)`.

---

### Task 3: Version, docs and release verification

**Files:**
- Modify: `version.properties` (`VERSION_NAME=2.3.3`, `VERSION_CODE=14`)
- Modify: `release-notes.md`, `README.md`
- Add: design + plan docs under `docs/superpowers/`

**Interfaces:**
- Produces release notes first section under 420 chars/8 lines describing Whiteness slider default 55.

- [ ] **Step 1: Update version, release notes and README**

Release notes top section `## Mtools 2.3.3`:
- Image to A4 PDF me **Whiteness** slider; default 55 softer; 0 natural grey, 100 pure white; dono images par ek saath; preview/PDF same.
README: Tool 2 Arrange bullet mentions Whiteness slider; tests count actual; version example 2.3.3; note history.
- [ ] **Step 2: Push and verify GitHub Actions**

Commit docs/code, push `main`; monitor Actions run to success; download release APK to `/tmp/opencode` only (small), verify SHA-256 matches release asset digest, `aapt2 dump badging` shows versionName `2.3.3`/versionCode `14`/label `Mtools`, `apksigner verify --print-certs` v2/v3 and pinned cert SHA-256; check job log `All tests passed`. Clean temp files and confirm `git status` clean.
