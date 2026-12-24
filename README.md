# Mtools

Do offline tools ek app me — **Passbook Maker** (bank account details se passbook-style A4 PDF)
aur **Image to A4 PDF** (1–2 images ko crop karke A4 page par arrange karke single-page PDF).
Poori UI native Android framework (Java + custom Views/Canvas) me hai: koi WebView nahi, koi
third-party library nahi.

## Features

### Home

- **Tools grid**: 2-column cards, `ToolRegistry` se banti hai (har tool ka icon, title, subtitle)
- Har card par tap karke tool khulta hai; gradient app bar, offline footer

### Tool 1 — Passbook Maker

- A4 page (210×297 mm); text block hamesha page ke **top se 8.5 cm** ke andar
- **Details** tab: CIF, Account Number, IFSC, A/C Holder, Occupation, Comm Address, Nominee
  Yes/No, MICR. Personal fields blank; defaults: IFSC `BARB0BUPGBX`, MICR `273454062`, Nominee `NO`;
  **Reset** se defaults wapas
- **Preview** tab: live A4 preview with guides (8.5 cm limit red, text area green, free space
  orange), legend, 2×2 stats (text height, bottom-from-top, remaining, font size) aur free space note
- **13 pt** max font (Courier Prime embedded, offline); details lambi hone par 0.5 pt steps me
  auto-shrink (min 6 pt); 180° flipped right-anchored text; labels 14 chars wide + `" : "`;
  continuation lines 17 spaces indent; line height 1.35; 8 rows (CIF → MICR)
- Muted grayscale **Baroda U.P. Bank watermark** (51 mm wide, centre 92 mm / 43 mm from top, 180°,
  9% opacity)
- Inputs live auto-UPPERCASE (cursor/selection preserve)
- **Download PDF** → `Downloads/bank-details.pdf`; **Share** → Android share sheet

### Tool 2 — Image to A4 PDF

- 2 image slots (**Image 1 · Front**, **Image 2 · Back**): gallery picker ya camera, thumbnail,
  **Crop / Replace / Remove**; slot 1 ya slot 2 akela bhi chalega
- **Crop** screen: dark scrim, white crop box with rule-of-thirds grid, drag inside to move,
  4 corner handles se aspect-preserving resize, **Rotate** 90° clockwise, **Reset**, **Done**
- **Arrange on A4** screen: A4 page canvas; image ko drag karke move karein ya corner handle se
  resize karein (aspect preserve, min width 10 mm, hamesha page ke andar); selected item par blue
  border + handles + size chip (`W × H mm`); quick actions **Side by side**, **Stack**, **Reset**;
  **Download PDF** → `Downloads/id-card.pdf`, **Share**
- Output: single-page portrait A4 `id-card.pdf`, bilkul arrange preview jaisa, crop applied,
  **koi watermark nahi**
- Session ke temp files `cacheDir/idpdf` + `cacheDir/media` me rehte hain aur tool band/exit hone
  par saaf ho jate hain

### Common

- **100% offline**: koi INTERNET permission nahi; CAMERA permission bhi nahi (system camera app
  ko `ACTION_IMAGE_CAPTURE` + writable content URI se invoke karta hai)
- Sirf `WRITE_EXTERNAL_STORAGE` (`maxSdkVersion=28`), Downloads save ke liye purane Android par
- Package ID `com.nikhilyadav.passbookmaker` (same rehta hai taaki existing install par update ho
  sake), app label **Mtools**; minSdk 24, target/compileSdk 34, Java 8

## Project structure

```
app/src/main/
  AndroidManifest.xml
  assets/
    baroda_watermark.webp                 <- grayscale passbook watermark
    fonts/CourierPrime-Regular.ttf        <- embedded passbook font
  java/com/nikhilyadav/passbookmaker/
    HomeActivity.java                     <- tools grid (ToolRegistry se)
    BaseToolActivity.java                 <- shared toolbar, snackbar, save/share PDF
    ToolSpec.java, ToolRegistry.java      <- tool registration
    PdfProvider.java                      <- share/media ContentProvider
    util/A4.java, FileNames.java, PdfStore.java
    passbook/
      PassbookActivity.java               <- form, tabs, live preview, export
      PassbookFormModel.java, PassbookLayout.java, PassbookLayoutEngine.java
      PassbookPageRenderer.java, PassbookPreviewView.java, PassbookPdfWriter.java
    idpdf/
      IdPdfActivity.java                  <- 2 slots, gallery/camera, crop handoff
      SlotSession.java                    <- pure slot/crop transaction state
      ImageUtils.java                     <- decode + EXIF, rotate, crop, temp PNG
      CropActivity.java, CropView.java    <- crop UI
      ArrangeActivity.java, ArrangeView.java <- arrange on A4
      ImagePdfWriter.java                 <- A4 PDF writer
      CropRect.java, CropMath.java, ImageMath.java, PlacedImage.java, ArrangeMath.java
  res/layout/, res/drawable/, res/values/  <- XML layouts, shapes/vectors, strings/colors
tests/java/com/nikhilyadav/passbookmaker/AllTests.java  <- pure-Java domain tests
scripts/run-tests.sh                    <- domain tests (javac + java, no Android needed)
scripts/build-apk.sh                    <- Gradle ke bina APK build
docs/superpowers/                       <- design, plan, mockups
.github/workflows/build-apk.yml         <- push par debug APK artifact
```

## Naya tool kaise add karein

1. Naya `Activity` banayein jo `BaseToolActivity` extend kare (toolbar ke liye
   `bindToolbar(title, subtitle, badge)`, messages ke liye `snack()`, PDF ke liye
   `savePdf(name, bytes)` / `sharePdf(name, bytes)`).
2. Launcher icon drawable add karein (`res/drawable/ic_*.xml`).
3. `ToolRegistry.java` me `TOOLS` list me ek `ToolSpec` entry add karein (id, title, subtitle,
   icon, accent colour, target Activity) aur `AndroidManifest.xml` me Activity declare karein.
4. Home grid khud-ba-khud naya card dikha dega — HomeActivity edit karne ki zarurat nahi.

## APK kaise banayein

**1. GitHub Actions:** repo me push karo → Actions tab → "Build APK" → artifact
`Mtools-debug-apk` download karo.

**2. Android Studio:** repo open karo, Gradle sync hone do, `Build > Build App Bundle(s) / APK(s) >
Build APK(s)`.

**3. Bina Gradle ke (command line):**

```bash
# chahiye: JDK 17+, aapt2, zipalign, apksigner, python3
ANDROID_JAR=/path/to/android-34/android.jar \
D8_JAR=/path/to/r8-9.6.3.jar \
./scripts/build-apk.sh
# -> dist/Mtools-2.0.apk
```

- `android.jar`: Android SDK platform 34
- `r8-9.6.3.jar` (d8): https://dl.google.com/dl/android/maven2/com/android/tools/r8/9.6.3/r8-9.6.3.jar
- Signing keystore `keystore/mtools-debug.keystore` par save rehta hai (gitignored), taaki naye
  versions purane install ke upar update ho sakein.

**Domain tests (pure Java, Android ki zarurat nahi):**

```bash
bash scripts/run-tests.sh
# -> All tests passed (20 tests)
```

## Notes

- Debug-signed APK hai; Play Store ke liye apna release keystore use karein.
- App koi internet permission nahi maangti; saara kaam aur data phone par hi rehta hai.
- Application ID `com.nikhilyadav.passbookmaker` (internal) same rakha gaya hai taaki existing
  install par update ho sake; app ka visible naam **Mtools** hai.
