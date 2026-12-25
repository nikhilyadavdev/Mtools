package com.nikhilyadav.passbookmaker;

import com.nikhilyadav.passbookmaker.idpdf.ArrangeMath;
import com.nikhilyadav.passbookmaker.idpdf.CropMath;
import com.nikhilyadav.passbookmaker.idpdf.CropRect;
import com.nikhilyadav.passbookmaker.idpdf.ImageMath;
import com.nikhilyadav.passbookmaker.idpdf.PlacedImage;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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

        if (!failures.isEmpty()) {
            for (String f : failures) System.out.println("FAIL " + f);
            System.out.println(failures.size() + " test(s) failed, " + passed + " passed");
            System.exit(1);
        }
        System.out.println("All tests passed (" + passed + " tests)");
    }
}
