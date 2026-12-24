package com.nikhilyadav.passbookmaker.idpdf;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure state for the two image slots and an in-flight crop. Paths are plain
 * strings; the UI layer owns bitmap loading and file deletion. A newly picked
 * image is staged until the crop succeeds so cancelling never destroys the
 * previously committed image.
 */
public final class SlotSession {
    private final String[] sourcePath = new String[2];
    private final String[] croppedPath = new String[2];

    private String stagedSourcePath;
    private int pendingCropSlot = -1;

    public String source(int slot) {
        return valid(slot) ? sourcePath[slot] : null;
    }

    public String cropped(int slot) {
        return valid(slot) ? croppedPath[slot] : null;
    }

    public int pendingCropSlot() {
        return pendingCropSlot;
    }

    public String pendingStagedSource() {
        return stagedSourcePath;
    }

    public boolean hasAnyCropped() {
        return croppedPath[0] != null || croppedPath[1] != null;
    }

    /**
     * Stages a newly picked image for a crop without touching the committed
     * slot. Returns any previous staged path that the caller should delete.
     */
    public String stageNewSource(int slot, String stagedPath) {
        if (!valid(slot) || stagedPath == null || stagedPath.isEmpty()) {
            throw new IllegalArgumentException("Invalid staged source");
        }
        String previous = stagedSourcePath;
        stagedSourcePath = stagedPath;
        pendingCropSlot = slot;
        return previous;
    }

    /**
     * Starts a re-crop of the slot's existing source. Returns any stale staged
     * path that the caller should delete.
     */
    public String beginRecrop(int slot) {
        if (!valid(slot) || sourcePath[slot] == null) return null;
        String previous = stagedSourcePath;
        stagedSourcePath = null;
        pendingCropSlot = slot;
        return previous;
    }

    /**
     * Cancels the in-flight crop without altering committed slots. Returns the
     * staged source path (if any) that the caller should delete.
     */
    public String discardPendingCrop() {
        String staged = stagedSourcePath;
        stagedSourcePath = null;
        pendingCropSlot = -1;
        return staged;
    }

    public static final class Commit {
        public final int slot;
        public final String sourcePath;
        public final String croppedPath;
        public final List<String> pathsToDelete;

        Commit(int slot, String sourcePath, String croppedPath, List<String> pathsToDelete) {
            this.slot = slot;
            this.sourcePath = sourcePath;
            this.croppedPath = croppedPath;
            this.pathsToDelete = pathsToDelete;
        }
    }

    /**
     * Commits the pending crop result. Returns null when there is no valid
     * pending crop. On success, superseded files are returned in the commit
     * for the caller to delete.
     */
    public Commit commitCrop(String newCroppedPath) {
        int slot = pendingCropSlot;
        if (!valid(slot) || newCroppedPath == null || newCroppedPath.isEmpty()) return null;

        List<String> toDelete = new ArrayList<String>();
        if (stagedSourcePath != null) {
            String oldSource = sourcePath[slot];
            String oldCropped = croppedPath[slot];
            if (oldSource != null && !oldSource.equals(stagedSourcePath)) toDelete.add(oldSource);
            if (oldCropped != null && !oldCropped.equals(newCroppedPath)) toDelete.add(oldCropped);
            sourcePath[slot] = stagedSourcePath;
            croppedPath[slot] = newCroppedPath;
        } else {
            String oldCropped = croppedPath[slot];
            if (oldCropped != null && !oldCropped.equals(newCroppedPath)) toDelete.add(oldCropped);
            croppedPath[slot] = newCroppedPath;
        }

        stagedSourcePath = null;
        pendingCropSlot = -1;
        return new Commit(slot, sourcePath[slot], newCroppedPath, toDelete);
    }

    /** Clears a corrupt cropped path while retaining the source; returns it for deletion. */
    public String clearCropped(int slot) {
        if (!valid(slot)) return null;
        String old = croppedPath[slot];
        croppedPath[slot] = null;
        return old;
    }

    /** Clears a slot and returns the files the caller should delete. */
    public List<String> removeSlot(int slot) {
        List<String> toDelete = new ArrayList<String>();
        if (!valid(slot)) return toDelete;
        String src = sourcePath[slot];
        String crop = croppedPath[slot];
        sourcePath[slot] = null;
        croppedPath[slot] = null;
        if (src != null && !src.equals(crop)) toDelete.add(src);
        if (crop != null) toDelete.add(crop);
        return toDelete;
    }

    public void restoreSlot(int slot, String source, String cropped) {
        if (!valid(slot)) return;
        sourcePath[slot] = source;
        croppedPath[slot] = cropped;
    }

    public void restorePending(String stagedPath, int slot) {
        if (!valid(slot)) {
            stagedSourcePath = null;
            pendingCropSlot = -1;
            return;
        }
        stagedSourcePath = stagedPath;
        pendingCropSlot = slot;
    }

    private static boolean valid(int slot) {
        return slot >= 0 && slot < 2;
    }
}
