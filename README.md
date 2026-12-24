# Mtools

Bank account details (CIF, Account Number, IFSC, A/C Holder, Occupation, Address, Nominee, MICR)
ko **passbook-style A4 PDF** me print/share karne wali Android app.

## Features

- Modern Material-style Android UI: gradient app bar, bottom navigation tabs (**Details** / **Preview**)
- Details tab: clean card form with labeled fields and fixed action bar (Download PDF / Share / Reset)
- Personal fields blank by default; **IFSC** and **MICR** pre-filled; **Nominee** is a Yes/No selector
- Preview tab: live A4 preview with guides (8.5 cm limit, text area, free space), legend and stat cards
- Faint grayscale **Baroda U.P. Bank logo watermark** (51 mm, 9% opacity) near the 8.5 cm line
- Typewriter / passbook-style monospace font (**Courier Prime** embedded in the HTML, offline)
- **13 pt** font (auto-fit chhota hota hai agar details lambi ho; kabhi 13 pt se bada nahi)
- Text hamesha page ke **top se 8.5 cm** ke andar rehta hai (red guide line se neeche nahi jata)
- 180° flipped layout: CIF NUMBER neeche, MICR CODE upar, lines **right se start** hokar upar badhti hain
- **Auto UPPERCASE** inputs
- **Download PDF** → Android ke Downloads folder me `bank-details.pdf` save
- **Share** → Android share sheet (WhatsApp, Gmail, Drive, etc.) me PDF file
- Preview screen ke hisaab se auto-scale hota hai (phone par poora A4 page dikhta hai)
- Browser me bhi chalta hai (HTML file): Download PDF = print → Save as PDF, Share = Web Share API

## Project structure

```
app/src/main/
  AndroidManifest.xml
  assets/index.html                 <- poora UI + PDF generator (single file, watermark included)
  java/com/nikhilyadav/passbookmaker/
    MainActivity.java               <- WebView + JS bridge (savePdf / sharePdf)
    PdfProvider.java                <- read-only ContentProvider for file sharing
  res/values/strings.xml, styles.xml
  res/mipmap-xxxhdpi/ic_launcher.png
scripts/build-apk.sh                <- Gradle ke bina APK build karne ka script
.github/workflows/build-apk.yml     <- GitHub Actions: push par APK artifact
```

## APK kaise banayein

**1. GitHub Actions (sabse aasan):** repo me push karo → Actions tab → "Build APK" → artifact
`Mtools-debug-apk` download karo (install ho jayega, debug-signed hai).

**2. Android Studio:** repo open karo, Gradle sync hone do, `Build > Build App Bundle(s) / APK(s) >
Build APK(s)`.

**3. Bina Gradle ke (command line):**

```bash
# jar/zip tools chahiye: JDK 17+, aapt2, zipalign, apksigner, python3
ANDROID_JAR=/path/to/android-34/android.jar \
D8_JAR=/path/to/r8-9.6.3.jar \
./scripts/build-apk.sh
# -> dist/Mtools-1.3.apk
```

- `android.jar`: Android SDK platform 34
- `r8-9.6.3.jar` (d8): https://dl.google.com/dl/android/maven2/com/android/tools/r8/9.6.3/r8-9.6.3.jar
- Signing keystore `keystore/mtools-debug.keystore` par save rehta hai (gitignored), taaki naye
  versions purane install ke upar update ho sakein.

## Notes

- Debug-signed APK hai; Play Store ke liye apna release keystore use karein.
- App koi internet permission nahi maangti; saara data phone par hi rehta hai.
- Application ID `com.nikhilyadav.passbookmaker` (internal) same rakha gaya hai taaki existing
  install par update ho sake; app ka visible naam **Mtools** hai.
