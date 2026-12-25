# Mtools

Teen offline tools ek app me — **Passbook Maker** (bank account details se passbook-style A4 PDF),
**Image to A4 PDF** (1–2 images ko crop karke A4 page par arrange karke low-ink scan ya colour
single-page PDF), aur
**Cash Counter** (bank cashier ke liye denomination-wise cash counting, payment apps aur
calendar-month receipts). Poori UI native Android framework (Java + custom Views/Canvas) me hai:
koi WebView nahi, koi third-party library nahi. App GitHub Releases se naya version check karke
in-app update kar sakti hai; saare tests/builds/releases GitHub Actions me hote hain.

## Features

### Home

- **Tools grid**: 2-column cards, `ToolRegistry` se banti hai (har tool ka icon, title, subtitle);
  app icon/launcher aur Home header me 2×2 tools-grid multi-tool logo
- Teeno tools ke liye accent tiles: blue Passbook, green Image to A4 PDF, orange Cash Counter
- Har card par tap karke tool khulta hai; rounded gradient app bar, installed version badge, footer
- **Modern UI**: blue/slate design system, rounded cards, filled inputs, readable Roboto
  typography aur consistent buttons (blue primary, soft-blue tonal, red danger)
- **Auto-update**: launch par GitHub Releases API se latest release check hota hai; agar naya
  version hai to custom update dialog (version chips + cleaned release notes) → APK in-app
  download custom progress bar ke saath → Android installer. Agar "install unknown apps"
  permission band ho to modern permission dialog se Settings khulta hai aur wapas aane par install
  automatically continue hota hai. Offline ya error par modern message dialog ya chupchap skip;
  "Baad me" se prompt band

### Tool 1 — Passbook Maker

- A4 page (210×297 mm); text block hamesha page ke **top se 8.5 cm** ke andar
- **Details** tab: CIF, Account Number, IFSC, A/C Holder, Occupation, Comm Address, Nominee
  Yes/No, MICR. Personal fields blank; defaults: IFSC `BARB0BUPGBX`, MICR `273454062`, Nominee `NO`;
  **Reset** se defaults wapas
- **Bank logo (watermark)** toggle (Details tab, default **OFF**): ON karne par live preview aur
  Download/Share PDF dono me Baroda U.P. Bank watermark dikhta hai; OFF par dono me nahi. Choice
  `SharedPreferences` me save rehti hai aur Reset se nahi badalti
- **Preview** tab: live A4 preview with guides (8.5 cm limit red, text area green, free space
  orange), legend, 2×2 stats (text height, bottom-from-top, remaining, font size) aur free space note
- **13 pt** max font (Courier Prime embedded, offline); details lambi hone par 0.5 pt steps me
  auto-shrink (min 6 pt); 180° flipped right-anchored text; labels 14 chars wide + `" : "`;
  continuation lines 17 spaces indent; line height 1.35; 8 rows (CIF → MICR)
- Muted grayscale **Baroda U.P. Bank watermark** (51 mm wide, centre 92 mm / 43 mm from top, 180°,
  9% opacity) — sirf tab jab Bank logo toggle ON ho
- Inputs live auto-UPPERCASE (cursor/selection preserve)
- **Download PDF** → `Downloads/bank-details.pdf`; **Share** → Android share sheet

### Tool 2 — Image to A4 PDF

- 2 image slots (**Image 1 · Front**, **Image 2 · Back**): gallery picker ya camera, thumbnail,
  **Crop / Replace / Remove**; slot 1 ya slot 2 akela bhi chalega; Replace par custom
  Gallery / Camera chooser dialog
- **Crop** screen: dark scrim, white crop box with rule-of-thirds grid, drag inside to move,
  4 corner handles se aspect-preserving resize, **Rotate** 90° clockwise, **Reset**, **Done**
- **Arrange on A4** screen: A4 page canvas; image ko drag karke move karein ya corner handle se
  resize karein (aspect preserve, min width 10 mm, hamesha page ke andar); selected item par blue
  border + handles + size chip (`W × H mm`); quick actions **Side by side**, **Stack**, **Reset**;
  **Print style** selector: **Scan · Low ink** (default) ya **Colour**. Scan mode pure-Java
  grayscale filter se paper ka yellow/grey tint aur shadow flatten karke background white
  karta hai, text/photo/QR visible rakhta hai aur printer ink bachata hai. Scan mode me
  **Whiteness** slider (0–100, default 55) dono images par ek saath lagta hai: kam value
  natural grey, zyada value pure white; preview aur Download/Share PDF same output dikhate
  hain; **Download PDF** → `Downloads/id-card.pdf`, **Share**
- Output: single-page portrait A4 `id-card.pdf`, bilkul arrange preview jaisa, crop applied,
  chuni hui print style ke saath, **koi watermark nahi**
- Session ke temp files `cacheDir/idpdf` + `cacheDir/media` me rehte hain aur tool band/exit hone
  par saaf ho jate hain

### Tool 3 — Cash Counter

- Bank cashier ke liye **denomination-wise counting**: ₹500, ₹200, ₹100, ₹50, ₹20, ₹10, ₹5 notes
  aur ₹2, ₹1 coins (koi ₹2000 option nahi); har denomination ka apna bada colour-coded custom vector
  note/coin illustration (central ₹ mark ke saath), bada editable quantity field, `−`/`+` stepper aur
  live amount
- **Cash Total** card me live cash total aur pieces count; neeche sticky **Grand Total** bar:
  `Grand Total = Cash Total + Payment Apps Total` (breakdown line ke saath)
- **Payment Apps** section: Paytm/PhonePe jaise app ka naam ek baar **Add App** se add karein —
  trim + whitespace collapse, max 28 chars, case-insensitive duplicate check; naam hamesha saved
  rehta hai aur har counting me amount field reset (0) ke saath dikhta hai. Remove icon custom
  confirmation dialog kholta hai; remove karne par saved naam aur current draft se amount hatega,
  purani saved receipts ka amount waisa hi rahega
- **No Done button**: har change turant totals update karta hai aur draft ~350 ms debounce ke saath
  internal storage me auto-save hota hai (Home/recents/process death ke baad bhi draft wapas).
  **Back** (toolbar ya system) counting finish karta hai:
  - naya non-empty draft → current date/time aur next sequential number ke saath receipt save
  - empty naya draft → kuch save nahi
  - edit draft → wahi receipt update (id, number aur original date/time preserve; edited timestamp
    set), koi duplicate nahi
  - edit draft poora zero → wahi receipt remove
- **History** button alag screen kholta hai jo sirf **current calendar month** ki receipts dikhati
  hai (latest first). Month summary card: month/year, month total, receipt count aur Cash + Apps
  breakdown; receipt-style cards par number, date/time, Grand Total, Cash/Apps chips aur chevron.
  Purane mahino ki receipts storage se prune ho jati hain; saved payment-app names kabhi prune nahi
  hote. Is mahine koi receipt na ho to clean empty state
- **Receipt detail**: receipt-paper card with Mtools brand, receipt number, date/time, sirf
  non-zero denomination lines (note/coin image, `₹500 × 20`, amount), non-zero payment-app lines,
  Cash total, Payment Apps total, highlighted Grand Total, edited timestamp (agar edit hui ho) aur
  auto-saved footer. **Edit Receipt** receipt ko Cash Counter me `EDIT` badge ke saath kholta hai;
  agar koi dusra active draft tha to pehle wahi safely save hota hai taaki koi count na kho'e.
  Receipt zero karke remove ho jaye to Receipt screen History par wapas chali jati hai
- **Storage**: pure-Java domain (`Denomination`, `CashCount`, `Receipt`, `CashStoreData`,
  `CashCodec`, `CashFormat`) + Android `CashRepository`; versioned JSON internal
  `filesDir/cash_counter.json` me atomic temp-file write aur `.bak` fallback ke saath save hota hai
  (app updates ke baad bhi safe rehta hai). Koi naya permission nahi

### Common

- **Teeno tools offline**: Passbook, A4 PDF aur Cash Counter bina internet ke kaam karte hain;
  network sirf optional GitHub Release update check/download ke liye use hota hai. CAMERA
  permission nahi (system camera app ko `ACTION_IMAGE_CAPTURE` + writable content URI se invoke
  karta hai)
- Permissions: `INTERNET` (update check/download only), `REQUEST_INSTALL_PACKAGES` (downloaded
  APK installer), aur `WRITE_EXTERNAL_STORAGE` (`maxSdkVersion=28`, Downloads save ke liye purane
  Android par)
- Package ID `com.nikhilyadav.passbookmaker` (same rehta hai taaki existing install par update ho
  sake), app label **Mtools**; minSdk 24, target/compileSdk 34, Java 8
- Version single source: `version.properties` (`VERSION_NAME`, `VERSION_CODE`); Home badge
  installed `versionName` dikhata hai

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
    PdfProvider.java                      <- share/media/update ContentProvider
    update/
      VersionCompare.java                 <- numeric release tag comparison
      UpdateRelease.java                  <- release metadata model
      GitHubReleases.java                 <- GitHub Releases API fetch/parse
      UpdateManager.java                  <- update dialog, download, installer launch
    util/A4.java, FileNames.java, PdfStore.java, UiDialogs.java
    passbook/
      PassbookActivity.java               <- form, tabs, live preview, export
      PassbookFormModel.java, PassbookLayout.java, PassbookLayoutEngine.java
      PassbookPageRenderer.java, PassbookPreviewView.java, PassbookPdfWriter.java
    idpdf/
      IdPdfActivity.java                  <- 2 slots, gallery/camera, crop handoff
      SlotSession.java, ImageUtils.java
      CropActivity.java, CropView.java    <- crop UI
      ArrangeActivity.java, ArrangeView.java <- arrange on A4
      ImagePdfWriter.java                 <- A4 PDF writer
      ScanFilter.java, ScanProcessor.java <- pure-Java low-ink grayscale scan filter
      CropRect.java, CropMath.java, ImageMath.java, PlacedImage.java, ArrangeMath.java
    cash/
      Denomination.java, CashCount.java, Receipt.java
      CashStoreData.java, CashCodec.java, CashFormat.java  <- pure-Java domain + JSON
      CashRepository.java                 <- atomic internal JSON storage + .bak fallback
      CashUi.java                         <- note/coin icon mapping + initial helper
      CashCounterActivity.java            <- counting, payment apps, draft auto-save
      CashHistoryActivity.java            <- calendar-month history + summary
      ReceiptActivity.java                <- receipt-paper detail + edit handoff
  res/layout/, res/drawable/, res/values/  <- XML layouts, shapes/vectors, strings/colors
version.properties                      <- VERSION_NAME / VERSION_CODE single source
release-notes.md                        <- GitHub Release notes (in-app dialog me bhi dikhte hain)
tests/java/com/nikhilyadav/passbookmaker/AllTests.java  <- pure-Java domain tests (43)
scripts/run-tests.sh                    <- domain tests (javac + java, no Android needed)
scripts/build-apk.sh                    <- Gradle ke bina signed APK build
docs/superpowers/                       <- design, plan, mockups
.github/workflows/build-apk.yml         <- push par tests + signed APK + GitHub Release
```

## Naya tool kaise add karein

1. Naya `Activity` banayein jo `BaseToolActivity` extend kare (toolbar ke liye
   `bindToolbar(title, subtitle, badge)`, messages ke liye `snack()`, PDF ke liye
   `savePdf(name, bytes)` / `sharePdf(name, bytes)`).
2. Launcher icon drawable add karein (`res/drawable/ic_*.xml`).
3. `ToolRegistry.java` me `TOOLS` list me ek `ToolSpec` entry add karein (id, title, subtitle,
   icon, accent colour, target Activity) aur `AndroidManifest.xml` me Activity declare karein.
4. Home grid khud-ba-khud naya card dikha dega. HomeActivity abhi `R.color.green`,
   `R.color.orange` aur default blue accents ke liye tile background chunta hai; koi naya accent
   colour ho to HomeActivity me uska tile background mapping add karein.

## APK kaise banayein (GitHub Actions)

Saare builds, tests aur releases **GitHub Actions** me hote hain — phone par koi build nahi karna.

- `main` par har push (ya Actions tab se manual **Build and Release APK** run) par workflow:
  1. JDK 17 + Android platform 34/build-tools 34.0.0 set up karta hai
  2. `scripts/run-tests.sh` chalata hai (43 pure-Java tests)
  3. `scripts/build-apk.sh` se signed APK banata hai
  4. GitHub Release `<tag>` (jaise `v2.3.0`) par `Mtools-<version>.apk` asset publish karta hai
  5. APK ko workflow artifact `Mtools-<version>-apk` ke roop me bhi upload karta hai
- Release asset hi in-app updater ka source hai:
  `https://github.com/nikhilyadavdev/Mtools/releases/latest`

**Naya version release karne ke liye (sirf push karo):**

1. `version.properties` me `VERSION_NAME` aur `VERSION_CODE` badhao (aur chaho to
   `release-notes.md` update karo; wahi release notes aur in-app dialog me dikhte hain).
2. Commit karke `main` par push karo — Actions tests + build karke naya Release publish kar dega.
3. CI APK ko release keystore se sign karta hai. v2.2.1+ installed users ko Home launch par
   custom update dialog milega aur in-app update chalega. v2.2.0 ya purane debug-signed APK ko
   ek baar uninstall karke naya APK install karna hoga (signing key change hui hai); v2.0 users
   ko bhi ek baar manual install karna hoga.

**Bina Gradle ke manual command (agar kabhi local machine par chahiye):**

```bash
# chahiye: JDK 17+, aapt2, zipalign, apksigner, python3 + release keystore
KEYSTORE=/path/to/mtools-release.keystore \
KEYSTORE_PASSWORD='<store-password>' KEY_PASSWORD='<key-password>' KEY_ALIAS=mtools-release \
ANDROID_JAR=/path/to/android-34/android.jar \
./scripts/build-apk.sh
# -> dist/Mtools-2.3.3.apk
```

- `android.jar`: Android SDK platform 34
- `scripts/build-apk.sh` system/SDK ka `d8` use karta hai; chaho to `D8_JAR=/path/to/r8-9.6.3.jar`
  ya `D8_BIN=d8` set kar sakte hain
- Release signing: GitHub Actions Secrets me `RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`,
  `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD` configured hain. CI release keystore se sign karta
  hai aur published APK ka certificate SHA-256 verify karta hai. Keystore repo me commit nahi hota.
- Signing key history: v2.2.0 tak debug key (`b098a9b8…7daebd`) use hui thi; v2.2.1 se release key
  (`31e4dd9f…259418`) use hoti hai. Isliye v2.2.0/purane install ko ek baar uninstall karke naya
  APK install karna hoga; uske baad in-app updates in-place chalenge.

**Domain tests (pure Java, Android ki zarurat nahi):**

```bash
bash scripts/run-tests.sh
# -> All tests passed (43 tests)
```

## Notes

- APK release keystore se signed hai; keystore aur passwords GitHub Actions Secrets aur local
  backup (`/root/mtools-release-backup/`) me hain. Is backup ko safe rakhein — future in-app
  updates ke liye wahi signing key chahiye. Play Store par publish karna ho to Play App Signing
  use karein.
- Teeno tools offline kaam karte hain; network sirf optional GitHub Release update check/download
  ke liye use hota hai. Downloaded APK `cacheDir/update/` me rehta hai aur update dialog me
  release notes dikhte hain.
- Cash Counter ka data internal `filesDir/cash_counter.json` me rehta hai, isliye app update ke
  baad bhi receipts aur saved payment-app names bane rehte hain; uninstall ya clear data par
  delete ho jata hai. History sirf current calendar month ki receipts rakhti hai.
- Application ID `com.nikhilyadav.passbookmaker` (internal) same rakha gaya hai taaki existing
  install par update ho sake; app ka visible naam **Mtools** hai.
- v2.0 me Tool 1 (Passbook Maker) open hote hi crash hota tha (`tab_details` / `tab_preview`
  `LinearLayout` ko `TextView` me cast karne se); v2.1.1 me labels alag bind hote hain aur
  crash fix hai. v2.1.2 me bank-logo toggle aur naya multi-tool icon add hua. v2.2.0 me
  poora UI modern refresh aur custom update dialogs add hue. v2.2.1 se APK release keystore
  se signed hota hai. v2.3.0 me Cash Counter tool add hua, v2.3.1 me note/coin images aur quantity input bade kiye gaye, v2.3.2 me Image to A4 PDF me Scan · Low ink print style add hua, aur v2.3.3 me Whiteness slider add hua.
