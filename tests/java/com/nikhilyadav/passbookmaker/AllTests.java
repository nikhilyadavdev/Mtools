package com.nikhilyadav.passbookmaker;

import com.nikhilyadav.passbookmaker.cash.CashCodec;
import com.nikhilyadav.passbookmaker.cash.CashCount;
import com.nikhilyadav.passbookmaker.cash.CashFormat;
import com.nikhilyadav.passbookmaker.cash.CashStoreData;
import com.nikhilyadav.passbookmaker.cash.Denomination;
import com.nikhilyadav.passbookmaker.cash.Receipt;
import com.nikhilyadav.passbookmaker.idpdf.ArrangeMath;
import com.nikhilyadav.passbookmaker.idpdf.CropMath;
import com.nikhilyadav.passbookmaker.idpdf.CropRect;
import com.nikhilyadav.passbookmaker.idpdf.ImageMath;
import com.nikhilyadav.passbookmaker.idpdf.PlacedImage;
import com.nikhilyadav.passbookmaker.idpdf.ScanFilter;
import com.nikhilyadav.passbookmaker.idpdf.SlotSession;
import com.nikhilyadav.passbookmaker.passbook.PassbookFormModel;
import com.nikhilyadav.passbookmaker.passbook.PassbookLayout;
import com.nikhilyadav.passbookmaker.passbook.PassbookLayoutEngine;
import com.nikhilyadav.passbookmaker.update.UpdateNotes;
import com.nikhilyadav.passbookmaker.update.UpdateRelease;
import com.nikhilyadav.passbookmaker.update.VersionCompare;
import com.nikhilyadav.passbookmaker.util.FileNames;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

/**
 * Dependency-free JVM test runner for the pure-Java domain classes.
 * Run with scripts/run-tests.sh.
 */
public final class AllTests {

    private static int passed = 0;
    private static final List<String> failures = new ArrayList<String>();

    private interface Body {
        void run() throws Exception;
    }

    private static void test(String name, Body body) {
        try {
            body.run();
            passed++;
        } catch (Throwable t) {
            failures.add(name + ": " + t.getMessage());
        }
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void assertFalse(boolean condition, String message) {
        if (condition) throw new AssertionError(message);
    }

    private static void assertEq(Object expected, Object actual, String message) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(message + " (expected=" + expected + ", actual=" + actual + ")");
        }
    }

    private static void assertNear(float expected, float actual, float tol, String message) {
        if (Float.isNaN(actual) || Math.abs(expected - actual) > tol) {
            throw new AssertionError(message + " (expected=" + expected + " +/- " + tol + ", actual=" + actual + ")");
        }
    }

    private static String repeat(String s, int n) {
        StringBuilder sb = new StringBuilder(s.length() * n);
        for (int i = 0; i < n; i++) sb.append(s);
        return sb.toString();
    }

    private static void fillRect(int[] px, int w, int x0, int y0, int x1, int y1, int color) {
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                px[y * w + x] = color;
            }
        }
    }

    private static int red(int argb) {
        return (argb >> 16) & 0xFF;
    }

    private static int green(int argb) {
        return (argb >> 8) & 0xFF;
    }

    private static int blue(int argb) {
        return argb & 0xFF;
    }

    private static long utc(int year, int month, int day, int hour, int minute, int second) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("GMT"));
        c.clear();
        c.set(year, month, day, hour, minute, second);
        return c.getTimeInMillis();
    }

    private static Map<String, String> defaultsWith(String key, String value) {
        Map<String, String> values = PassbookFormModel.defaultValues();
        values.put(key, value);
        return values;
    }

    public static void main(String[] args) {
        test("defaults map has 8 ordered keys and expected defaults", new Body() {
            public void run() {
                Map<String, String> values = PassbookFormModel.defaultValues();
                assertEq(Arrays.asList("cif", "acct", "ifsc", "holder", "occ", "addr", "nom", "micr"),
                        new ArrayList<String>(values.keySet()), "key order");
                assertEq("", values.get("cif"), "cif blank");
                assertEq("", values.get("acct"), "acct blank");
                assertEq("BARB0BUPGBX", values.get("ifsc"), "ifsc default");
                assertEq("", values.get("holder"), "holder blank");
                assertEq("", values.get("occ"), "occ blank");
                assertEq("", values.get("addr"), "addr blank");
                assertEq("NO", values.get("nom"), "nominee default");
                assertEq("273454062", values.get("micr"), "micr default");
            }
        });

        test("normalize trims, collapses whitespace and uppercases", new Body() {
            public void run() {
                assertEq("RAM KUMAR", PassbookFormModel.normalize("  ram \n\t kumar  "), "normalize");
                assertEq("", PassbookFormModel.normalize("   "), "blank normalize");
                assertEq("", PassbookFormModel.normalize(null), "null normalize");
                assertEq("A B C", PassbookFormModel.normalize("a\r\n b\tc"), "mixed whitespace");
            }
        });

        test("default layout: 8 rows, 13pt, fits within 8.5cm and width", new Body() {
            public void run() {
                PassbookLayout l = PassbookLayoutEngine.compute(PassbookFormModel.defaultValues());
                assertEq(8, l.rows.size(), "row count");
                assertNear(13f, l.fontSizePt, 0.0001f, "font size");
                assertTrue(l.insideLimit, "inside limit");
                assertEq("IFSC           : BARB0BUPGBX", l.rows.get(2), "IFSC row");
                assertNear(49.566f, l.textHeightMm, 0.05f, "text height");
                assertNear(64.566f, l.textBottomMm, 0.05f, "text bottom");
                assertNear(217.434f, l.freeHeightMm, 0.05f, "free height");
                assertTrue(l.usedWidthMm <= 140.01f, "used width " + l.usedWidthMm);
                assertNear(195f, l.rightEdgeMm, 0.001f, "right edge");
            }
        });

        test("row baselines run from top downward in 180-degree order", new Body() {
            public void run() {
                PassbookLayout l = PassbookLayoutEngine.compute(PassbookFormModel.defaultValues());
                float b0 = l.rowBaselineFromTopMm(0);
                float b1 = l.rowBaselineFromTopMm(1);
                float b7 = l.rowBaselineFromTopMm(7);
                assertTrue(b0 > b7, "row 0 below row 7 in top coordinates");
                assertNear(6.19125f, b0 - b1, 0.01f, "adjacent baseline spacing");
                assertNear(7f * 6.19125f, b0 - b7, 0.01f, "full baseline span");
                assertNear(15f + 7f * 6.19125f + 4.1776f, b0, 0.02f, "row 0 baseline from top");
            }
        });

        test("long address shrinks font and stays inside 85mm limit", new Body() {
            public void run() {
                String longAddress = repeat("123 LONG SOCIETY ROAD NEAR BIG TEMPLE BEHIND BUS STAND DISTRICT CENTRE ", 4);
                PassbookLayout l = PassbookLayoutEngine.compute(defaultsWith("addr", longAddress));
                assertTrue(l.fontSizePt < 13f, "font should shrink, got " + l.fontSizePt);
                assertTrue(l.fontSizePt >= 6f, "font should not go below 6pt");
                assertTrue(l.insideLimit, "inside limit");
                assertTrue(l.textBottomMm <= 85.01f, "bottom " + l.textBottomMm);
            }
        });

        test("extreme unbroken input stops at 6pt without hanging", new Body() {
            public void run() {
                PassbookLayout l = PassbookLayoutEngine.compute(defaultsWith("addr", repeat("A", 600)));
                assertNear(6f, l.fontSizePt, 0.0001f, "min font size");
                assertTrue(!l.rows.isEmpty(), "rows non-empty");
            }
        });

        test("FileNames safe name and MIME inference", new Body() {
            public void run() {
                assertEq("my_id_card.pdf", FileNames.safePdfName("my id card", "x.pdf"), "safe name");
                assertEq("fallback.pdf", FileNames.safePdfName("   ", "fallback.pdf"), "blank fallback");
                assertEq("report.PDF", FileNames.safePdfName("report.PDF", "x.pdf"), "existing extension kept");
                assertEq("a_b_c.pdf", FileNames.safePdfName("a/b:c", "x.pdf"), "sanitized");
                assertEq("application/pdf", FileNames.mimeFor("file.PDF"), "PDF mime");
                assertEq("image/jpeg", FileNames.mimeFor("photo.jpg"), "jpg mime");
                assertEq("image/jpeg", FileNames.mimeFor("photo.JPEG"), "jpeg mime");
                assertEq("image/png", FileNames.mimeFor("scan.png"), "png mime");
                assertEq("application/octet-stream", FileNames.mimeFor("data.unknown"), "unknown mime");
            }
        });

        test("crop move clamps to image bounds", new Body() {
            public void run() {
                CropRect out = CropMath.move(new CropRect(0.2f, 0.2f, 0.8f, 0.8f), 0.5f, -0.5f, 0.05f);
                assertNear(0.4f, out.left, 0.0001f, "left");
                assertNear(0f, out.top, 0.0001f, "top");
                assertNear(1f, out.right, 0.0001f, "right");
                assertNear(0.6f, out.bottom, 0.0001f, "bottom");
            }
        });

        test("crop corner resize preserves opposite corner, bounds and minimum side", new Body() {
            public void run() {
                CropRect br = CropMath.resizeCorner(new CropRect(0f, 0f, 0.5f, 0.5f),
                        CropMath.BR, 0.8f, 0.7f, 0.05f);
                assertNear(0f, br.left, 0.0001f, "BR left");
                assertNear(0f, br.top, 0.0001f, "BR top");
                assertNear(0.8f, br.right, 0.0001f, "BR right");
                assertNear(0.7f, br.bottom, 0.0001f, "BR bottom");

                CropRect tl = CropMath.resizeCorner(CropRect.full(), CropMath.TL, 2f, 2f, 0.05f);
                assertNear(0.95f, tl.left, 0.0001f, "TL left min side");
                assertNear(0.95f, tl.top, 0.0001f, "TL top min side");
                assertNear(1f, tl.right, 0.0001f, "TL right anchored");
                assertNear(1f, tl.bottom, 0.0001f, "TL bottom anchored");

                CropRect[] results = new CropRect[]{
                        br, tl,
                        CropMath.resizeCorner(CropRect.full(), CropMath.TR, -3f, 0.4f, 0.05f),
                        CropMath.resizeCorner(CropRect.full(), CropMath.BL, 0.3f, 4f, 0.05f)
                };
                for (CropRect r : results) {
                    assertTrue(r.left >= 0f && r.top >= 0f && r.right <= 1f && r.bottom <= 1f,
                            "crop within 0..1");
                    assertTrue(r.right - r.left >= 0.05f - 0.0001f, "min width");
                    assertTrue(r.bottom - r.top >= 0.05f - 0.0001f, "min height");
                }
            }
        });

        test("arrange reset lays two images side by side inside page", new Body() {
            public void run() {
                List<PlacedImage> items = new ArrayList<PlacedImage>();
                items.add(new PlacedImage("a", 1.6f, 50f));
                items.add(new PlacedImage("b", 1.6f, 50f));
                ArrangeMath.reset(items);
                PlacedImage a = items.get(0), b = items.get(1);
                assertTrue(a.xMm >= 10f - 0.001f, "x1 >= 10");
                assertTrue(b.xMm >= 109f - 0.001f, "x2 >= 109");
                assertTrue(a.wMm <= 91f + 0.001f && b.wMm <= 91f + 0.001f, "widths <= 91");
                assertTrue(a.xMm + a.wMm <= b.xMm + 0.001f, "no horizontal overlap");
                assertNear(15f, a.yMm, 0.001f, "y1");
                assertNear(15f, b.yMm, 0.001f, "y2");
                for (PlacedImage p : items) {
                    assertTrue(p.xMm >= 0 && p.yMm >= 0, "non-negative");
                    assertTrue(p.xMm + p.wMm <= 210f + 0.001f, "inside width");
                    assertTrue(p.yMm + p.hMm <= 297f + 0.001f, "inside height");
                    assertNear(1.6f, p.wMm / p.hMm, 0.001f, "aspect");
                }
            }
        });

        test("arrange stack keeps gap and stays inside page", new Body() {
            public void run() {
                List<PlacedImage> items = new ArrayList<PlacedImage>();
                items.add(new PlacedImage("a", 1.6f, 50f));
                items.add(new PlacedImage("b", 1.6f, 50f));
                ArrangeMath.autoLayout(items, true);
                PlacedImage a = items.get(0), b = items.get(1);
                assertTrue(a.yMm + a.hMm + 8f <= b.yMm + 0.001f, "vertical gap >= 8");
                assertTrue(b.yMm + b.hMm <= 297f + 0.001f, "inside page");
                for (PlacedImage p : items) {
                    assertNear(105f, p.xMm + p.wMm / 2f, 0.01f, "centered x");
                    assertTrue(p.wMm <= 120f + 0.001f, "max stack width 120");
                    assertNear(1.6f, p.wMm / p.hMm, 0.001f, "aspect");
                }
            }
        });

        test("arrange move clamps at left/top and right/bottom", new Body() {
            public void run() {
                PlacedImage p = new PlacedImage("a", 1.6f, 80f);
                ArrangeMath.moveTo(p, -50f, -50f);
                assertNear(0f, p.xMm, 0.001f, "clamped x");
                assertNear(0f, p.yMm, 0.001f, "clamped y");
                ArrangeMath.moveTo(p, 500f, 500f);
                assertNear(210f, p.xMm + p.wMm, 0.001f, "right edge");
                assertNear(297f, p.yMm + p.hMm, 0.001f, "bottom edge");
            }
        });

        test("arrange resize keeps aspect, minimum width and inside page", new Body() {
            public void run() {
                PlacedImage p = new PlacedImage("a", 1.6f, 50f);
                p.xMm = 20f;
                p.yMm = 20f;
                ArrangeMath.resizeCorner(p, ArrangeMath.BR, 500f, 500f);
                assertTrue(p.xMm >= 0 && p.yMm >= 0, "non-negative");
                assertTrue(p.xMm + p.wMm <= 210f + 0.001f, "inside width");
                assertTrue(p.yMm + p.hMm <= 297f + 0.001f, "inside height");
                assertNear(1.6f, p.wMm / p.hMm, 0.001f, "aspect after BR resize");
                assertNear(20f, p.xMm, 0.001f, "TL anchor x");
                assertNear(20f, p.yMm, 0.001f, "TL anchor y");

                PlacedImage tiny = new PlacedImage("b", 1.6f, 50f);
                tiny.xMm = 40f;
                tiny.yMm = 40f;
                ArrangeMath.resizeCorner(tiny, ArrangeMath.BR, 0f, 0f);
                assertTrue(tiny.wMm >= 10f - 0.001f, "min width >= 10, got " + tiny.wMm);
                assertNear(1.6f, tiny.wMm / tiny.hMm, 0.001f, "aspect after tiny resize");
                assertTrue(tiny.xMm + tiny.wMm <= 210f + 0.001f, "tiny inside width");
                assertTrue(tiny.yMm + tiny.hMm <= 297f + 0.001f, "tiny inside height");
            }
        });

        test("ImageMath sample size caps longest side at maxDim", new Body() {
            public void run() {
                assertEq(2, ImageMath.sampleSizeFor(4000, 3000, 2048), "4000x3000");
                assertEq(1, ImageMath.sampleSizeFor(2048, 100, 2048), "already small");
                assertEq(4, ImageMath.sampleSizeFor(5000, 3000, 2048), "5000x3000");
                assertEq(1, ImageMath.sampleSizeFor(300, 200, 2048), "tiny");
            }
        });

        test("ImageMath crop minimum fraction enforces 32 px on both sides", new Body() {
            public void run() {
                assertNear(32f / 2048f, ImageMath.minCropFraction(2048, 2048), 0.00001f,
                        "2048 square");
                assertNear(32f / 1024f, ImageMath.minCropFraction(2048, 1024), 0.00001f,
                        "2048x1024 limited by short side");
                assertNear(32f / 480f, ImageMath.minCropFraction(640, 480), 0.00001f,
                        "640x480 limited by height");
                assertNear(1f, ImageMath.minCropFraction(16, 16), 0.00001f,
                        "tiny image clamps to 1");
            }
        });

        test("slot session: cancelling a new image crop leaves slot empty and returns staged file", new Body() {
            public void run() {
                SlotSession s = new SlotSession();
                assertEq(null, s.stageNewSource(0, "src1"), "no prior staged");
                assertEq(null, s.source(0), "not committed before crop");
                String discarded = s.discardPendingCrop();
                assertEq("src1", discarded, "staged path returned for deletion");
                assertEq(null, s.source(0), "source stays empty");
                assertEq(null, s.cropped(0), "cropped stays empty");
                assertFalse(s.hasAnyCropped(), "nothing arranged");
            }
        });

        test("slot session: cancelling replacement crop keeps previous image intact", new Body() {
            public void run() {
                SlotSession s = new SlotSession();
                s.stageNewSource(0, "src1");
                SlotSession.Commit first = s.commitCrop("crop1");
                assertTrue(first != null && first.pathsToDelete.isEmpty(), "first commit");

                assertEq(null, s.stageNewSource(0, "src2"), "no prior staged");
                assertEq("src1", s.source(0), "old source still committed");
                assertEq("crop1", s.cropped(0), "old crop still committed");
                assertEq("src2", s.discardPendingCrop(), "staged replacement returned");
                assertEq("src1", s.source(0), "old source survives cancel");
                assertEq("crop1", s.cropped(0), "old crop survives cancel");
            }
        });

        test("slot session: replacement commit swaps files and deletes old pair", new Body() {
            public void run() {
                SlotSession s = new SlotSession();
                s.stageNewSource(0, "src1");
                s.commitCrop("crop1");
                s.stageNewSource(0, "src2");
                SlotSession.Commit commit = s.commitCrop("crop2");
                assertTrue(commit != null, "commit returned");
                assertEq(0, commit.slot, "slot");
                assertEq("src2", commit.sourcePath, "new source");
                assertEq("crop2", commit.croppedPath, "new crop");
                assertEq(Arrays.asList("src1", "crop1"), commit.pathsToDelete, "old files deleted");
                assertEq("src2", s.source(0), "source updated");
                assertEq("crop2", s.cropped(0), "crop updated");
                assertTrue(s.hasAnyCropped(), "has cropped");
            }
        });

        test("slot session: recrop keeps source and replaces only old crop", new Body() {
            public void run() {
                SlotSession s = new SlotSession();
                s.stageNewSource(1, "src2");
                s.commitCrop("crop2");
                assertEq(null, s.beginRecrop(1), "no staged source");
                assertEq(null, s.discardPendingCrop(), "cancel recrop has nothing staged");
                assertEq("src2", s.source(1), "source kept after recrop cancel");
                assertEq("crop2", s.cropped(1), "old crop kept after recrop cancel");

                s.beginRecrop(1);
                SlotSession.Commit commit = s.commitCrop("crop2b");
                assertTrue(commit != null, "recrop commit");
                assertEq("src2", s.source(1), "source unchanged");
                assertEq("crop2b", s.cropped(1), "new crop");
                assertEq(Arrays.asList("crop2"), commit.pathsToDelete, "only old crop deleted");
            }
        });

        test("slot session: removing a slot returns source and crop for deletion", new Body() {
            public void run() {
                SlotSession s = new SlotSession();
                s.stageNewSource(0, "src1");
                s.commitCrop("crop1");
                assertEq(Arrays.asList("src1", "crop1"), s.removeSlot(0), "removed files");
                assertEq(null, s.source(0), "source cleared");
                assertEq(null, s.cropped(0), "crop cleared");
                assertFalse(s.hasAnyCropped(), "no cropped left");
            }
        });

        test("version compare: newer release tags are detected", new Body() {
            public void run() {
                assertTrue(VersionCompare.isNewer("v2.1", "2.0"), "v2.1 > 2.0");
                assertTrue(VersionCompare.isNewer("2.0.1", "2.0"), "2.0.1 > 2.0");
                assertTrue(VersionCompare.isNewer("v2.10", "2.9"), "v2.10 > 2.9");
                assertTrue(VersionCompare.isNewer("v3", "2.99"), "v3 > 2.99");
                assertTrue(VersionCompare.isNewer("v2.2-beta", "2.1"), "v2.2-beta > 2.1");
                assertFalse(VersionCompare.isNewer("v2.1", "2.1"), "same version");
                assertFalse(VersionCompare.isNewer("v2.1.0", "2.1"), "trailing zero equal");
                assertFalse(VersionCompare.isNewer("v2.1-beta", "2.1"), "prerelease equal");
                assertFalse(VersionCompare.isNewer("v2.0", "2.1"), "older release");
            }
        });

        test("version compare: blank or malformed tags are never newer", new Body() {
            public void run() {
                assertFalse(VersionCompare.isNewer(null, "2.1"), "null latest");
                assertFalse(VersionCompare.isNewer("", "2.1"), "blank latest");
                assertFalse(VersionCompare.isNewer("v", "2.1"), "bare v");
                assertFalse(VersionCompare.isNewer("latest", "2.1"), "non numeric");
                assertFalse(VersionCompare.isNewer("2.x", "2.1"), "bad segment");
                assertFalse(VersionCompare.isNewer("2..1", "2.0"), "empty segment");
                assertFalse(VersionCompare.isNewer("2.1", null), "null current");
                assertFalse(VersionCompare.isNewer("2.1", ""), "blank current");
            }
        });


        test("update notes: markdown is cleaned into readable bullets", new Body() {
            public void run() {
                String raw = "## Mtools 2.2.0\n\n"
                        + "- New: **Modern UI** aur `strings` clean\n"
                        + "* Fix: **buttons** colors\n"
                        + "---\n"
                        + "Plain __note__ line\n";
                assertEq("• New: Modern UI aur strings clean\n"
                        + "• Fix: buttons colors\n"
                        + "Plain note line", UpdateNotes.format(raw, 500), "cleaned notes");
            }
        });

        test("update notes: only the first release section is shown", new Body() {
            public void run() {
                String raw = "## Mtools 2.2.0\n- New: **UI**\n## Mtools 2.1.2\n- Old: logo\n";
                assertEq("• New: UI", UpdateNotes.format(raw, 500), "first section only");
            }
        });

        test("update notes: null, blank or headings-only input returns empty", new Body() {
            public void run() {
                assertEq("", UpdateNotes.format(null, 300), "null");
                assertEq("", UpdateNotes.format("   \n\n  ", 300), "blank");
                assertEq("", UpdateNotes.format("## Mtools 2.2.0\n---\n## Notes", 300), "headings only");
                assertEq("", UpdateNotes.format("- **  **", 300), "empty bullet");
            }
        });

        test("update notes: long notes are truncated with ellipsis", new Body() {
            public void run() {
                String raw = "- " + repeat("a", 50);
                String out = UpdateNotes.format(raw, 20);
                assertEq(20, out.length(), "length");
                assertTrue(out.endsWith("…"), "ellipsis");
                assertTrue(out.startsWith("• aaaa"), "prefix kept");
                assertEq("…", UpdateNotes.format("hello", 1), "single char limit");
                assertEq(52, UpdateNotes.format(raw, 0).length(), "zero means unlimited");
            }
        });

        test("update release model exposes asset and page details", new Body() {
            public void run() {
                UpdateRelease r = new UpdateRelease("v2.1",
                        "https://example.com/Mtools-2.1.apk",
                        "https://example.com/release", "notes");
                assertEq("v2.1", r.version(), "version");
                assertEq("https://example.com/Mtools-2.1.apk", r.apkUrl(), "apk url");
                assertEq("https://example.com/release", r.pageUrl(), "page url");
                assertEq("notes", r.notes(), "notes");
                assertTrue(r.hasApk(), "has apk");
                assertFalse(new UpdateRelease("v2.1", null, null, null).hasApk(), "missing apk");
            }
        });

        test("cash denominations: 9 values in descending order with notes and coins", new Body() {
            public void run() {
                int[] expected = {500, 200, 100, 50, 20, 10, 5, 2, 1};
                Denomination[] all = Denomination.values();
                assertEq(9, Denomination.COUNT, "count");
                assertEq(9, all.length, "enum length");
                for (int i = 0; i < expected.length; i++) {
                    assertEq(expected[i], all[i].rupees(), "value at " + i);
                }
                for (int i = 0; i < 7; i++) {
                    assertEq(Denomination.Kind.NOTE, all[i].kind(), "note " + all[i]);
                    assertFalse(all[i].isCoin(), "not coin " + all[i]);
                }
                assertEq(Denomination.Kind.COIN, all[7].kind(), "2 coin");
                assertEq(Denomination.Kind.COIN, all[8].kind(), "1 coin");
                assertTrue(all[8].isCoin(), "1 is coin");
            }
        });

        test("cash count: sample notes, coin and payment apps add up to grand total", new Body() {
            public void run() {
                CashCount c = new CashCount();
                c.setQuantity(Denomination.NOTE_500, 20);
                c.setQuantity(Denomination.NOTE_200, 10);
                c.setQuantity(Denomination.NOTE_100, 5);
                c.setQuantity(Denomination.COIN_1, 1);
                assertEq(12501L, c.cashTotal(), "cash total");
                assertEq(36L, c.pieceCount(), "piece count");
                assertEq(0L, c.paymentTotal(), "no payments yet");
                c.setPayment("Paytm", 1500);
                c.setPayment("PhonePe", 1000);
                assertEq(2500L, c.paymentTotal(), "payment total");
                assertEq(15001L, c.grandTotal(), "grand total");
                assertEq(1500L, c.paymentAmount("Paytm"), "paytm amount");
                assertEq(0L, c.paymentAmount("Missing"), "missing app is zero");
                assertFalse(c.isEmpty(), "non-empty");
                assertTrue(new CashCount().isEmpty(), "blank count is empty");
            }
        });

        test("cash count: negative clamps to zero, zero payment removes and copy isolates", new Body() {
            public void run() {
                CashCount c = new CashCount();
                c.setQuantity(Denomination.NOTE_10, -5);
                assertEq(0L, c.quantity(Denomination.NOTE_10), "negative quantity clamped");
                c.setPayment("A", 100);
                c.setPayment("A", 0);
                assertEq(0, c.payments().size(), "zero payment removed");
                c.setPayment("A", -50);
                assertEq(0, c.payments().size(), "negative payment ignored");
                c.setQuantity(Denomination.NOTE_5, 2);
                CashCount copy = c.copy();
                copy.setQuantity(Denomination.NOTE_5, 5);
                copy.setPayment("B", 250);
                assertEq(2L, c.quantity(Denomination.NOTE_5), "original qty isolated");
                assertEq(10L, c.cashTotal(), "original total");
                assertEq(25L, copy.cashTotal(), "copy total");
                assertEq(0L, c.paymentTotal(), "original payments isolated");
                assertEq(250L, copy.paymentTotal(), "copy payment");
            }
        });

        test("payment apps: names normalize, dedupe case-insensitively and remove safely", new Body() {
            public void run() {
                CashStoreData s = new CashStoreData();
                assertEq("Phone Pe UPI", CashStoreData.normalizeAppName("  Phone \n Pe\tUPI "), "normalize");
                assertTrue(s.addPaymentApp("  Paytm "), "add paytm");
                assertFalse(s.addPaymentApp("paytm"), "case-insensitive duplicate");
                assertTrue(s.addPaymentApp("PhonePe"), "add phonepe");
                assertEq(Arrays.asList("Paytm", "PhonePe"), s.paymentApps(), "order preserved");
                assertFalse(s.addPaymentApp("   "), "blank rejected");
                assertFalse(s.addPaymentApp(repeat("x", 29)), "too long rejected");
                String longName = repeat("x", 28);
                assertTrue(s.addPaymentApp(longName), "max length accepted");

                CashCount draft = s.draft();
                draft.setQuantity(Denomination.NOTE_100, 1);
                draft.setPayment("Paytm", 200);
                Receipt saved = s.finishDraft(1000L);
                s.draft().setPayment("Paytm", 300);
                assertTrue(s.removePaymentApp("Paytm"), "remove saved app");
                assertEq(Arrays.asList("PhonePe", longName), s.paymentApps(), "app list after remove");
                assertEq(0L, s.draft().paymentAmount("Paytm"), "draft payment cleared");
                assertEq(200L, s.findReceipt(saved.id()).count().paymentAmount("Paytm"),
                        "old receipt keeps app amount");
            }
        });

        test("cash store: finish draft creates numbered receipts and empty draft saves nothing", new Body() {
            public void run() {
                CashStoreData s = new CashStoreData();
                s.draft().setQuantity(Denomination.NOTE_500, 2);
                Receipt r1 = s.finishDraft(1000L);
                assertTrue(r1 != null, "created receipt");
                assertEq(1, r1.number(), "first number");
                assertEq(1000L, r1.createdAt(), "created at");
                assertEq(1000L, r1.updatedAt(), "updated at");
                assertEq(1000L, r1.count().cashTotal(), "total copied");
                assertTrue(s.draft().isEmpty(), "draft reset");
                assertEq(null, s.draftEditingId(), "edit id cleared");
                assertEq(1, s.receipts().size(), "one receipt");
                assertEq(null, s.finishDraft(2000L), "empty draft saves nothing");
                assertEq(1, s.receipts().size(), "still one receipt");

                s.draft().setQuantity(Denomination.NOTE_100, 1);
                Receipt r2 = s.finishDraft(1500L);
                assertEq(2, r2.number(), "second number");
                assertEq(r2.id(), s.receipts().get(0).id(), "newer first");
                assertEq(r1.id(), s.receipts().get(1).id(), "older second");
                s.draft().setQuantity(Denomination.NOTE_100, 1);
                Receipt r3 = s.finishDraft(3000L);
                assertEq(3, r3.number(), "third number");
                assertEq(r3.id(), s.receipts().get(0).id(), "latest first even after clock jump");
            }
        });

        test("cash store: edit updates same receipt preserving created time; zeroed edit removes", new Body() {
            public void run() {
                CashStoreData s = new CashStoreData();
                s.draft().setQuantity(Denomination.NOTE_200, 1);
                s.draft().setPayment("Paytm", 50);
                Receipt saved = s.finishDraft(1000L);

                assertTrue(s.beginEdit(saved.id(), 2000L), "begin edit");
                assertEq(saved.id(), s.draftEditingId(), "draft edit id");
                assertEq(200L, s.draft().cashTotal(), "loaded cash");
                assertEq(50L, s.draft().paymentAmount("Paytm"), "loaded payment");
                s.draft().setQuantity(Denomination.NOTE_200, 3);
                s.draft().setPayment("Paytm", 100);
                Receipt updated = s.finishDraft(3000L);
                assertTrue(updated != null, "updated receipt");
                assertEq(saved.id(), updated.id(), "same id");
                assertEq(saved.number(), updated.number(), "same number");
                assertEq(1000L, updated.createdAt(), "created time preserved");
                assertEq(3000L, updated.updatedAt(), "updated time set");
                assertEq(700L, updated.count().grandTotal(), "updated total");
                assertTrue(updated.isEdited(), "marked edited");
                assertEq(1, s.receipts().size(), "no duplicate");
                assertEq(null, s.draftEditingId(), "edit cleared");
                assertTrue(s.draft().isEmpty(), "draft cleared");

                assertTrue(s.beginEdit(saved.id(), 4000L), "begin edit to zero");
                for (Denomination d : Denomination.values()) s.draft().setQuantity(d, 0);
                s.draft().setPayment("Paytm", 0);
                assertEq(null, s.finishDraft(5000L), "zeroed edit returns null");
                assertEq(0, s.receipts().size(), "zeroed receipt removed");
                assertTrue(s.draft().isEmpty(), "draft cleared after removal");
                assertEq(null, s.draftEditingId(), "edit id cleared after removal");
            }
        });

        test("cash store: beginEdit safely saves any other active draft and resumes same edit", new Body() {
            public void run() {
                CashStoreData s = new CashStoreData();
                s.draft().setQuantity(Denomination.NOTE_100, 2);
                Receipt first = s.finishDraft(1000L);
                s.draft().setQuantity(Denomination.NOTE_100, 2);

                assertTrue(s.beginEdit(first.id(), 2000L), "begin edit another");
                assertEq(2, s.receipts().size(), "active draft finalized first");
                Receipt autoSaved = null;
                for (Receipt r : s.receipts()) {
                    if (!r.id().equals(first.id())) autoSaved = r;
                }
                assertTrue(autoSaved != null, "auto saved draft exists");
                assertEq(2, autoSaved.number(), "auto saved number");
                assertEq(200L, autoSaved.count().cashTotal(), "auto saved total");
                assertEq(first.id(), s.draftEditingId(), "target loaded for edit");
                assertEq(200L, s.draft().cashTotal(), "target values loaded");

                s.draft().setQuantity(Denomination.NOTE_100, 4);
                assertTrue(s.beginEdit(first.id(), 3000L), "same target resumes");
                assertEq(400L, s.draft().cashTotal(), "draft changes kept");
                assertEq(2, s.receipts().size(), "no extra receipt");
                assertEq(first.id(), s.draftEditingId(), "same edit id");
            }
        });

        test("cash store: prune keeps only current calendar month in given timezone", new Body() {
            public void run() {
                TimeZone gmt = TimeZone.getTimeZone("GMT");
                long decStart = utc(2026, Calendar.DECEMBER, 1, 0, 0, 0);
                CashStoreData s = new CashStoreData();
                s.addPaymentApp("Paytm");
                s.draft().setQuantity(Denomination.NOTE_100, 1);
                Receipt old = s.finishDraft(decStart - 1);
                s.draft().setQuantity(Denomination.NOTE_200, 1);
                Receipt current = s.finishDraft(decStart);
                assertTrue(s.beginEdit(old.id(), decStart + 1000), "editing old draft");
                s.pruneForMonth(decStart + 5000, gmt);
                assertEq(1, s.receipts().size(), "one current receipt");
                assertEq(current.id(), s.receipts().get(0).id(), "current kept");
                assertEq(Arrays.asList("Paytm"), s.paymentApps(), "apps survive prune");
                assertEq(null, s.draftEditingId(), "stale edit id cleared");
                assertEq(100L, s.draft().cashTotal(), "draft values retained, now new");

                long receiptTs = utc(2026, Calendar.DECEMBER, 1, 0, 0, 0);
                long nowTs = utc(2026, Calendar.DECEMBER, 1, 9, 0, 0);
                CashStoreData gmtStore = new CashStoreData();
                gmtStore.draft().setQuantity(Denomination.NOTE_10, 1);
                gmtStore.finishDraft(receiptTs);
                gmtStore.pruneForMonth(nowTs, gmt);
                assertEq(1, gmtStore.receipts().size(), "same month in GMT");

                CashStoreData laStore = new CashStoreData();
                laStore.draft().setQuantity(Denomination.NOTE_10, 1);
                laStore.finishDraft(receiptTs);
                laStore.pruneForMonth(nowTs, TimeZone.getTimeZone("America/Los_Angeles"));
                assertEq(0, laStore.receipts().size(), "previous month in Los Angeles");
            }
        });

        test("cash codec: full store round-trip preserves special app names and draft", new Body() {
            public void run() {
                CashStoreData s = new CashStoreData();
                s.addPaymentApp("Paytm");
                String tricky = "PhonePe \"UPI\" \\ & Co";
                s.addPaymentApp(tricky);
                s.draft().setQuantity(Denomination.NOTE_500, 3);
                s.draft().setQuantity(Denomination.COIN_2, 4);
                s.draft().setPayment("Paytm", 1250);
                s.draft().setPayment(tricky, 500);
                s.finishDraft(1000L);
                s.draft().setQuantity(Denomination.NOTE_100, 7);
                s.draft().setPayment("Paytm", 99);

                String json = CashCodec.encode(s);
                CashStoreData d = CashCodec.decode(json);
                assertEq(s.paymentApps(), d.paymentApps(), "app names escaped");
                assertEq(700L, d.draft().cashTotal(), "draft cash");
                assertEq(99L, d.draft().paymentAmount("Paytm"), "draft payment");
                assertEq(null, d.draftEditingId(), "draft editing null");
                assertEq(1, d.receipts().size(), "receipt count");
                Receipt r = d.receipts().get(0);
                assertEq(1508L, r.count().cashTotal(), "cash total");
                assertEq(1750L, r.count().paymentTotal(), "payment total");
                assertEq(3258L, r.count().grandTotal(), "grand total");
                assertEq(1250L, r.count().paymentAmount("Paytm"), "paytm");
                assertEq(500L, r.count().paymentAmount(tricky), "tricky name exact");

                assertTrue(d.beginEdit(r.id(), 2000L), "begin edit");
                CashStoreData d2 = CashCodec.decode(CashCodec.encode(d));
                assertEq(r.id(), d2.draftEditingId(), "editing id round-trip");
                assertEq(1508L, d2.draft().cashTotal(), "editing draft cash");
            }
        });

        test("cash codec: blank input is empty store and malformed JSON throws", new Body() {
            public void run() {
                CashStoreData empty = CashCodec.decode(CashCodec.encode(new CashStoreData()));
                assertEq(0, empty.paymentApps().size(), "empty apps");
                assertEq(0, empty.receipts().size(), "empty receipts");
                assertTrue(empty.draft().isEmpty(), "empty draft");
                CashStoreData fromNull = CashCodec.decode(null);
                CashStoreData fromBlank = CashCodec.decode("  \n ");
                assertEq(0, fromNull.receipts().size(), "null input empty");
                assertEq(0, fromBlank.receipts().size(), "blank input empty");

                boolean threw = false;
                try {
                    CashCodec.decode("{not json");
                } catch (IllegalArgumentException e) {
                    threw = true;
                }
                assertTrue(threw, "malformed JSON throws");
                boolean badVersion = false;
                try {
                    CashCodec.decode("{\"version\":99}");
                } catch (IllegalArgumentException e) {
                    badVersion = true;
                }
                assertTrue(badVersion, "unsupported version throws");
            }
        });

        test("cash format: Indian grouping and receipt date labels", new Body() {
            public void run() {
                assertEq("₹0", CashFormat.rupees(0), "zero");
                assertEq("₹999", CashFormat.rupees(999), "hundreds");
                assertEq("₹1,000", CashFormat.rupees(1000), "thousand");
                assertEq("₹99,999", CashFormat.rupees(99999), "five digits");
                assertEq("₹1,00,000", CashFormat.rupees(100000), "lakh");
                assertEq("₹1,23,45,678", CashFormat.rupees(12345678), "crore");
                assertEq("-₹1,00,000", CashFormat.rupees(-100000), "negative");
                long ts = utc(2026, Calendar.DECEMBER, 25, 6, 5, 0);
                TimeZone gmt = TimeZone.getTimeZone("GMT");
                assertEq("25 Dec 2026", CashFormat.date(ts, gmt), "date");
                assertEq("6:05 am", CashFormat.time(ts, gmt), "time");
                assertEq("25 Dec 2026, 6:05 am", CashFormat.dateTime(ts, gmt), "dateTime");
                assertEq("December 2026", CashFormat.monthLabel(ts, gmt), "monthLabel");
                assertEq("DEC", CashFormat.monthBadge(ts, gmt), "monthBadge");
            }
        });

        test("id scan filter: tinted paper turns near-white while photo and text stay visible", new Body() {
            public void run() {
                int w = 120;
                int h = 80;
                int[] px = new int[w * h];
                Arrays.fill(px, 0xFFE6D7CD);
                fillRect(px, w, 20, 20, 50, 60, 0xFFA08278);
                fillRect(px, w, 65, 20, 110, 26, 0xFF232323);
                fillRect(px, w, 65, 35, 100, 41, 0xFF232323);
                fillRect(px, w, 65, 50, 105, 56, 0xFF232323);
                fillRect(px, w, 65, 65, 95, 71, 0xFF232323);

                ScanFilter.grayscaleScan(px, w, h);

                int paper = px[5 * w + 5];
                assertTrue(red(paper) >= 245, "paper becomes near-white at default: " + red(paper));
                assertTrue(red(paper) == green(paper) && green(paper) == blue(paper),
                        "paper is neutral gray");
                int photo = px[35 * w + 30];
                int pv = red(photo);
                assertTrue(pv >= 90 && pv <= 200, "photo midtone preserved: " + pv);
                assertTrue(red(photo) == green(photo) && green(photo) == blue(photo),
                        "scan output is grayscale");
                int text = px[22 * w + 80];
                assertTrue(red(text) <= 15, "dark text stays dark: " + red(text));
                assertTrue((text & 0xFF000000) == 0xFF000000, "output stays opaque");
            }
        });

        test("id scan filter: uneven warm paper gradient is whitened", new Body() {
            public void run() {
                int w = 160;
                int h = 100;
                int[] px = new int[w * h];
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        int base = 190 + (50 * x) / (w - 1);
                        int r = Math.min(255, base + 10);
                        int g = Math.max(0, base - 10);
                        int b = Math.max(0, base - 20);
                        px[y * w + x] = 0xFF000000 | (r << 16) | (g << 8) | b;
                    }
                }
                fillRect(px, w, 140, 40, 155, 60, 0xFF303030);

                ScanFilter.grayscaleScan(px, w, h);

                int left = px[20 * w + 10];
                int right = px[20 * w + 145];
                assertTrue(red(left) >= 190, "darker gradient paper lifted: " + red(left));
                assertTrue(red(right) >= 245, "bright gradient paper near white: " + red(right));
                assertTrue(red(left) == green(left) && green(left) == blue(left),
                        "gradient paper is neutral gray");
                int text = px[50 * w + 147];
                assertTrue(red(text) <= 15, "text on gradient stays dark: " + red(text));
            }
        });

        test("id scan filter: dark photo without paper stays grayscale without blowing out", new Body() {
            public void run() {
                int w = 80;
                int h = 60;
                int[] px = new int[w * h];
                Arrays.fill(px, 0xFF644028);
                fillRect(px, w, 10, 10, 30, 30, 0xFF805030);

                ScanFilter.grayscaleScan(px, w, h);

                int bg = px[5 * w + 5];
                assertTrue(red(bg) >= 50 && red(bg) <= 110, "dark scene not blown out: " + red(bg));
                assertTrue(red(bg) == green(bg) && green(bg) == blue(bg), "dark scene grayscale");
                int shape = px[20 * w + 20];
                assertTrue(red(shape) > red(bg), "lighter shape remains lighter");
            }
        });

        test("id scan filter: uniform light paper is white and invalid input is safe", new Body() {
            public void run() {
                int w = 40;
                int h = 30;
                int[] px = new int[w * h];
                Arrays.fill(px, 0xFFE6DCD2);

                ScanFilter.grayscaleScan(px, w, h);

                assertEq(0xFFFFFFFF, px[5 * w + 5], "uniform tinted paper turns white");
                assertEq(0xFFFFFFFF, px[20 * w + 20], "uniform tinted paper center white");

                ScanFilter.grayscaleScan(null, 0, 0);
                int[] tooShort = new int[]{0xFF123456};
                ScanFilter.grayscaleScan(tooShort, 10, 10);
                assertEq(0xFF123456, tooShort[0], "invalid buffer remains untouched");
            }
        });

        test("id scan filter: whiteness controls paper tone and clamps range", new Body() {
            public void run() {
                int w = 40;
                int h = 30;
                int[] base = new int[w * h];
                Arrays.fill(base, 0xFFE6DCD2);
                int[] low = Arrays.copyOf(base, base.length);
                int[] mid = Arrays.copyOf(base, base.length);
                int[] high = Arrays.copyOf(base, base.length);

                ScanFilter.grayscaleScan(low, w, h, 0);
                ScanFilter.grayscaleScan(mid, w, h, 55);
                ScanFilter.grayscaleScan(high, w, h, 100);

                int lowV = red(low[5 * w + 5]);
                int midV = red(mid[5 * w + 5]);
                int highV = red(high[5 * w + 5]);
                assertTrue(lowV >= 180 && lowV <= 230, "low whiteness keeps natural paper tone: " + lowV);
                assertTrue(midV > lowV, "more whiteness brightens paper");
                assertTrue(highV >= 250, "max whiteness gives near-white paper: " + highV);
                assertTrue(red(high[5 * w + 5]) == green(high[5 * w + 5])
                        && green(high[5 * w + 5]) == blue(high[5 * w + 5]),
                        "whiteness output is grayscale");
                assertTrue((high[5 * w + 5] & 0xFF000000) == 0xFF000000, "whiteness output stays opaque");

                int[] under = Arrays.copyOf(base, base.length);
                int[] zero = Arrays.copyOf(base, base.length);
                int[] over = Arrays.copyOf(base, base.length);
                int[] hundred = Arrays.copyOf(base, base.length);
                ScanFilter.grayscaleScan(under, w, h, -20);
                ScanFilter.grayscaleScan(zero, w, h, 0);
                ScanFilter.grayscaleScan(over, w, h, 250);
                ScanFilter.grayscaleScan(hundred, w, h, 100);
                assertTrue(Arrays.equals(under, zero), "-20 clamps to 0");
                assertTrue(Arrays.equals(over, hundred), "250 clamps to 100");

                int[] tooShort = new int[]{0xFF123456};
                ScanFilter.grayscaleScan(tooShort, 10, 10, 50);
                assertEq(0xFF123456, tooShort[0], "invalid whiteness buffer remains untouched");

                int dw = 80;
                int dh = 60;
                int[] darkBase = new int[dw * dh];
                Arrays.fill(darkBase, 0xFF644028);
                fillRect(darkBase, dw, 10, 10, 30, 30, 0xFF805030);
                int[] dark0 = Arrays.copyOf(darkBase, darkBase.length);
                int[] dark100 = Arrays.copyOf(darkBase, darkBase.length);
                ScanFilter.grayscaleScan(dark0, dw, dh, 0);
                ScanFilter.grayscaleScan(dark100, dw, dh, 100);
                assertTrue(Arrays.equals(dark0, dark100), "dark scene stays plain grayscale at any whiteness");
                int darkV = red(dark0[5 * dw + 5]);
                assertTrue(darkV >= 60 && darkV <= 90, "dark scene not whitened: " + darkV);
                assertTrue(red(dark0[5 * dw + 5]) == green(dark0[5 * dw + 5])
                        && green(dark0[5 * dw + 5]) == blue(dark0[5 * dw + 5]),
                        "dark scene grayscale");
            }
        });

        if (!failures.isEmpty()) {
            for (String f : failures) System.out.println("FAIL " + f);
            System.out.println(failures.size() + " test(s) failed, " + passed + " passed");
            System.exit(1);
        }
        System.out.println("All tests passed (" + passed + " tests)");
    }
}
