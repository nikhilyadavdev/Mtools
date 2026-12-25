package com.nikhilyadav.passbookmaker.cash;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Quantities for all nine denominations plus payment-app amounts for one
 * counting draft or saved receipt.
 */
public final class CashCount {
    private final long[] quantities;
    private final LinkedHashMap<String, Long> payments;

    public CashCount() {
        quantities = new long[Denomination.COUNT];
        payments = new LinkedHashMap<String, Long>();
    }

    private CashCount(long[] quantities, LinkedHashMap<String, Long> payments) {
        this.quantities = quantities;
        this.payments = payments;
    }

    public long quantity(Denomination denomination) {
        if (denomination == null) return 0L;
        return quantities[denomination.ordinal()];
    }

    /** Stores a quantity; negative values clamp to zero. */
    public void setQuantity(Denomination denomination, long quantity) {
        if (denomination == null) return;
        quantities[denomination.ordinal()] = Math.max(0L, quantity);
    }

    public long[] quantities() {
        return quantities.clone();
    }

    public long cashTotal() {
        long total = 0L;
        Denomination[] all = Denomination.values();
        for (int i = 0; i < all.length; i++) {
            total += quantities[i] * all[i].rupees();
        }
        return total;
    }

    /** Total pieces of notes and coins counted, regardless of value. */
    public long pieceCount() {
        long total = 0L;
        for (long quantity : quantities) total += quantity;
        return total;
    }

    public long paymentAmount(String appName) {
        if (appName == null) return 0L;
        Long amount = payments.get(appName);
        return amount == null ? 0L : amount;
    }

    /**
     * Stores an app amount; non-positive amounts remove the entry so blank
     * apps never appear on receipts.
     */
    public void setPayment(String appName, long amount) {
        if (appName == null || appName.trim().isEmpty()) return;
        if (amount <= 0L) {
            payments.remove(appName);
        } else {
            payments.put(appName, amount);
        }
    }

    public void removePayment(String appName) {
        if (appName != null) payments.remove(appName);
    }

    /** Read-only copy of positive payment entries in insertion order. */
    public Map<String, Long> payments() {
        return Collections.unmodifiableMap(new LinkedHashMap<String, Long>(payments));
    }

    public long paymentTotal() {
        long total = 0L;
        for (Long amount : payments.values()) {
            if (amount != null) total += amount;
        }
        return total;
    }

    public long grandTotal() {
        return cashTotal() + paymentTotal();
    }

    public boolean isEmpty() {
        for (long quantity : quantities) {
            if (quantity > 0L) return false;
        }
        for (Long amount : payments.values()) {
            if (amount != null && amount > 0L) return false;
        }
        return true;
    }

    public CashCount copy() {
        long[] q = quantities.clone();
        LinkedHashMap<String, Long> p = new LinkedHashMap<String, Long>(payments);
        return new CashCount(q, p);
    }
}
