package com.nikhilyadav.passbookmaker.cash;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.TimeZone;

/**
 * Complete Cash Counter storage state: persistent payment-app names,
 * finalized receipts for the current month, and the active auto-saved draft.
 */
public final class CashStoreData {
    public static final int MAX_APP_NAME_LENGTH = 28;

    private final List<String> paymentApps;
    private final List<Receipt> receipts;
    private CashCount draft;
    private String draftEditingId;

    public CashStoreData() {
        paymentApps = new ArrayList<String>();
        receipts = new ArrayList<Receipt>();
        draft = new CashCount();
        draftEditingId = null;
    }

    /** Used by CashCodec; sanitizes names and drops duplicate receipts. */
    CashStoreData(List<String> apps, List<Receipt> loadedReceipts,
                  CashCount loadedDraft, String editingId) {
        this();
        if (apps != null) {
            for (String app : apps) addPaymentApp(app);
        }
        if (loadedReceipts != null) {
            for (Receipt receipt : loadedReceipts) {
                if (receipt != null && findReceipt(receipt.id()) == null) {
                    receipts.add(receipt);
                }
            }
        }
        sortReceipts();
        if (loadedDraft != null) draft = loadedDraft.copy();
        draftEditingId = editingId;
        if (draftEditingId != null && findReceipt(draftEditingId) == null) {
            draftEditingId = null;
        }
    }

    public List<String> paymentApps() {
        return Collections.unmodifiableList(new ArrayList<String>(paymentApps));
    }

    /** Receipts newest-first (createdAt descending, then receipt number). */
    public List<Receipt> receipts() {
        return Collections.unmodifiableList(new ArrayList<Receipt>(receipts));
    }

    /** Live mutable draft; UI writes to it and schedules persistence. */
    public CashCount draft() {
        return draft;
    }

    public String draftEditingId() {
        return draftEditingId;
    }

    public static String normalizeAppName(String raw) {
        if (raw == null) return "";
        return raw.trim().replaceAll("\\s+", " ");
    }

    /**
     * Adds a trimmed, whitespace-collapsed app name up to 28 chars.
     * Returns false for blank, too-long or case-insensitive duplicates.
     */
    public boolean addPaymentApp(String rawName) {
        String name = normalizeAppName(rawName);
        if (name.isEmpty() || name.length() > MAX_APP_NAME_LENGTH) return false;
        for (String existing : paymentApps) {
            if (existing.equalsIgnoreCase(name)) return false;
        }
        paymentApps.add(name);
        return true;
    }

    /**
     * Removes a saved app name and clears its amount from the current draft.
     * Finalized receipts keep their payment amount untouched.
     */
    public boolean removePaymentApp(String name) {
        if (name == null) return false;
        String matched = null;
        for (String existing : paymentApps) {
            if (existing.equals(name)) {
                matched = existing;
                break;
            }
        }
        if (matched == null) {
            for (String existing : paymentApps) {
                if (existing.equalsIgnoreCase(name)) {
                    matched = existing;
                    break;
                }
            }
        }
        if (matched == null) return false;
        paymentApps.remove(matched);
        draft.removePayment(matched);
        return true;
    }

    public Receipt findReceipt(String id) {
        if (id == null) return null;
        for (Receipt receipt : receipts) {
            if (receipt.id().equals(id)) return receipt;
        }
        return null;
    }

    /**
     * Loads a saved receipt into the draft for editing. Any other active draft
     * is finalized first so entered values are never lost. Repeating beginEdit
     * for the same receipt resumes the current edit draft.
     */
    public boolean beginEdit(String receiptId, long now) {
        if (receiptId == null) return false;
        if (receiptId.equals(draftEditingId)) {
            return findReceipt(receiptId) != null;
        }
        if (draftEditingId != null || !draft.isEmpty()) {
            finishDraft(now);
        }
        Receipt target = findReceipt(receiptId);
        if (target == null) return false;
        draft = target.count();
        draftEditingId = target.id();
        return true;
    }

    /**
     * Finishes the current draft:
     * - new non-empty draft -> new numbered receipt
     * - edit non-empty draft -> updates same receipt (keeps id/number/createdAt)
     * - empty edit draft -> deletes that receipt
     * - empty new draft -> saves nothing
     * Draft and edit id are always cleared afterwards.
     */
    public Receipt finishDraft(long now) {
        long timestamp = now > 0L ? now : System.currentTimeMillis();
        String editingId = draftEditingId;
        CashCount content = draft;
        boolean empty = content.isEmpty();
        draft = new CashCount();
        draftEditingId = null;

        if (editingId != null) {
            int index = indexOfReceipt(editingId);
            if (index >= 0) {
                if (empty) {
                    receipts.remove(index);
                    return null;
                }
                Receipt existing = receipts.get(index);
                Receipt updated = existing.updated(content, timestamp);
                receipts.set(index, updated);
                sortReceipts();
                return updated;
            }
            if (empty) return null;
            return insertNew(content, timestamp);
        }

        if (empty) return null;
        return insertNew(content, timestamp);
    }

    /**
     * Keeps only receipts whose createdAt falls in the same calendar
     * month/year as "now" in the supplied timezone. Saved app names are never
     * pruned. A stale draft edit id is cleared but draft values remain.
     */
    public void pruneForMonth(long now) {
        pruneForMonth(now, TimeZone.getDefault());
    }

    public void pruneForMonth(long now, TimeZone timeZone) {
        TimeZone tz = timeZone == null ? TimeZone.getDefault() : timeZone;
        Calendar current = Calendar.getInstance(tz);
        current.setTimeInMillis(now);
        int year = current.get(Calendar.YEAR);
        int month = current.get(Calendar.MONTH);
        Iterator<Receipt> iterator = receipts.iterator();
        while (iterator.hasNext()) {
            Receipt receipt = iterator.next();
            Calendar created = Calendar.getInstance(tz);
            created.setTimeInMillis(receipt.createdAt());
            if (created.get(Calendar.YEAR) != year || created.get(Calendar.MONTH) != month) {
                iterator.remove();
            }
        }
        if (draftEditingId != null && findReceipt(draftEditingId) == null) {
            draftEditingId = null;
        }
    }

    private Receipt insertNew(CashCount content, long timestamp) {
        int nextNumber = 1;
        for (Receipt receipt : receipts) {
            if (receipt.number() >= nextNumber) nextNumber = receipt.number() + 1;
        }
        String id = "R" + timestamp + "-" + nextNumber;
        while (findReceipt(id) != null) {
            nextNumber++;
            id = "R" + timestamp + "-" + nextNumber;
        }
        Receipt created = new Receipt(id, nextNumber, timestamp, timestamp, content);
        receipts.add(created);
        sortReceipts();
        return created;
    }

    private int indexOfReceipt(String id) {
        for (int i = 0; i < receipts.size(); i++) {
            if (receipts.get(i).id().equals(id)) return i;
        }
        return -1;
    }

    private void sortReceipts() {
        Collections.sort(receipts, new Comparator<Receipt>() {
            @Override
            public int compare(Receipt a, Receipt b) {
                if (a.createdAt() != b.createdAt()) {
                    return a.createdAt() > b.createdAt() ? -1 : 1;
                }
                if (a.number() != b.number()) return a.number() > b.number() ? -1 : 1;
                return a.id().compareTo(b.id());
            }
        });
    }
}
