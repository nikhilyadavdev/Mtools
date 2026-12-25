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
  "$ROOT/app/src/main/java/com/nikhilyadav/passbookmaker/idpdf/ScanFilter.java" \
  "$ROOT/app/src/main/java/com/nikhilyadav/passbookmaker/idpdf/SlotSession.java" \
  "$ROOT/app/src/main/java/com/nikhilyadav/passbookmaker/update/VersionCompare.java" \
  "$ROOT/app/src/main/java/com/nikhilyadav/passbookmaker/update/UpdateRelease.java" \
  "$ROOT/app/src/main/java/com/nikhilyadav/passbookmaker/update/UpdateNotes.java" \
  "$ROOT/app/src/main/java/com/nikhilyadav/passbookmaker/cash/Denomination.java" \
  "$ROOT/app/src/main/java/com/nikhilyadav/passbookmaker/cash/CashCount.java" \
  "$ROOT/app/src/main/java/com/nikhilyadav/passbookmaker/cash/Receipt.java" \
  "$ROOT/app/src/main/java/com/nikhilyadav/passbookmaker/cash/CashFormat.java" \
  "$ROOT/app/src/main/java/com/nikhilyadav/passbookmaker/cash/CashStoreData.java" \
  "$ROOT/app/src/main/java/com/nikhilyadav/passbookmaker/cash/CashCodec.java" \
  "$ROOT/tests/java/com/nikhilyadav/passbookmaker/AllTests.java"
java -cp "$OUT" com.nikhilyadav.passbookmaker.AllTests
