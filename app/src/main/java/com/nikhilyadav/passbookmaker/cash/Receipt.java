package com.nikhilyadav.passbookmaker.cash;

/** Immutable saved counting receipt. Editing preserves id/number/created time. */
public final class Receipt {
    private final String id;
    private final int number;
    private final long createdAt;
    private final long updatedAt;
    private final CashCount count;

    public Receipt(String id, int number, long createdAt, long updatedAt, CashCount count) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("Receipt id required");
        }
        if (number <= 0) {
            throw new IllegalArgumentException("Receipt number must be positive");
        }
        if (createdAt <= 0L || updatedAt <= 0L) {
            throw new IllegalArgumentException("Receipt timestamps must be positive");
        }
        if (count == null) {
            throw new IllegalArgumentException("Receipt count required");
        }
        this.id = id;
        this.number = number;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.count = count.copy();
    }

    public String id() {
        return id;
    }

    public int number() {
        return number;
    }

    public long createdAt() {
        return createdAt;
    }

    public long updatedAt() {
        return updatedAt;
    }

    public CashCount count() {
        return count.copy();
    }

    public boolean isEdited() {
        return updatedAt > createdAt;
    }

    public Receipt updated(CashCount newCount, long now) {
        return new Receipt(id, number, createdAt, Math.max(now, createdAt), newCount);
    }
}
