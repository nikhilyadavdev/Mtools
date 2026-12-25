package com.nikhilyadav.passbookmaker.cash;

/**
 * Fixed rupee denominations counted by Cash Counter, in descending order.
 * Kept pure-Java so totals and storage can be tested without Android.
 */
public enum Denomination {
    NOTE_500(500, Kind.NOTE),
    NOTE_200(200, Kind.NOTE),
    NOTE_100(100, Kind.NOTE),
    NOTE_50(50, Kind.NOTE),
    NOTE_20(20, Kind.NOTE),
    NOTE_10(10, Kind.NOTE),
    NOTE_5(5, Kind.NOTE),
    COIN_2(2, Kind.COIN),
    COIN_1(1, Kind.COIN);

    public enum Kind {
        NOTE,
        COIN
    }

    public static final int COUNT = 9;

    private final int rupees;
    private final Kind kind;

    Denomination(int rupees, Kind kind) {
        this.rupees = rupees;
        this.kind = kind;
    }

    public int rupees() {
        return rupees;
    }

    public Kind kind() {
        return kind;
    }

    public boolean isCoin() {
        return kind == Kind.COIN;
    }
}
