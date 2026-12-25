# Scan Whiteness Slider (Design)

Date: 2026-12-25

## Intent

v2.3.2 ke Scan · Low ink default output kuch users ko zyada white lag raha hai.
Arrange screen par ek Whiteness control do taaki user scan ki safedi kam/zyada kar
sake, aur setting dono images par ek saath lage. PDF/Share output preview jaisa hi ho.

## User decisions

- Control: **slider** (presets ya per-image control nahi), Scan mode me visible.
- Default: **55 / 100** (v2.3.2 ke 100 se softer).
- Slider ki value **dono images par same** apply hogi.
- Colour mode aur existing crop/arrange behavior unchanged.

## Goals / non-goals

- Goals: whiteness 0–100 adjustable; default 55; live preview after short debounce;
  Download/Share current whiteness ka processed output use karein; pure-Java filter
  testable; no new libraries.
- Non-goals: per-image whiteness, OCR, colour enhancement, separate PDF copy.

## Approaches considered

- **Slider on Arrange screen (picked):** continuous control, compact row, applies
  to all placed images together; matches user's "dono ek sath adjust" request.
- Preset chips (Natural / Balanced / Pure white): simpler but less control and user
  asked for adjustment option.
- Per-image slider or slider in crop screen: more UI/state and does not adjust both
  together on the arrange page.

## Behaviour

- Arrange screen me Print style row ke neeche Whiteness row:
  label `Whiteness`, numeric value, aur framework `SeekBar` (max 100, default 55).
- Row sirf Scan mode me visible; Colour mode me gone.
- Slider move par value label turant update; 180 ms debounce ke baad dono images
  current whiteness se background thread par reprocess hoti hain. Processing ke
  dauran purana preview dikhta rahega, progress spinner chalega, aur Download/Share
  disabled rahenge.
- Scan complete hone par preview naye scanBitmaps se replace; PDF/Share wahi
  scanBitmaps use karta hai. Scan fail ho to pehle jaisa Colour mode fallback.
- Screen destroy par pending debounce callback remove aur late worker result recycle.

## Filter math (pure Java `ScanFilter`)

- `DEFAULT_WHITENESS = 55`; naya overload
  `grayscaleScan(int[] pixels, int width, int height, int whiteness)`.
  Purana 3-arg overload `DEFAULT_WHITENESS` use karega. Whiteness 0..100 clamp.
- `s = whiteness / 100.0`; background estimate pehle jaisa (paper-bright weighted
  illumination + box blur).
- `flat = gray * 255 / bg`; background flatten blend: `mixed = gray + (flat - gray) * s`
  (0 = natural greyscale, 100 = full paper whitening).
- Tone: `black = 40 + 15*s`, `white = 255 - 25*s`, `gamma = 1.0 + 0.03*s`.
- Snap: `whiteSnap = 0.985 - 0.065*smoothstep(clamp((s-0.5)/0.5, 0, 1))`,
  `blackSnap = 0.02 + 0.03*s`; LUT `mixed` par apply hota hai.
- Dark scenes (`p90 < 140`) pehle jaisa plain grayscale rehte hain.
- Output hamesha opaque neutral grayscale (`0xFFvvvvvv`).

## Version / delivery

- `VERSION_NAME=2.3.3`, `VERSION_CODE=14`; release-notes aur README update.
- Tests GitHub Actions par; phone/local heavy build nahi. Release asset
  `Mtools-2.3.3.apk` verify SHA-256, badging aur apksigner signature.
