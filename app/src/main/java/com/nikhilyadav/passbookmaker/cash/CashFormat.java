package com.nikhilyadav.passbookmaker.cash;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Pure-Java Indian rupee grouping and English date labels for receipts. */
public final class CashFormat {
    private CashFormat() {
    }

    /** Formats an integer with Indian grouping: 1234567 -> "12,34,567". */
    public static String number(long value) {
        boolean negative = value < 0L;
        String digits = Long.toString(value);
        if (negative) digits = digits.substring(1);
        String grouped;
        if (digits.length() <= 3) {
            grouped = digits;
        } else {
            String lastThree = digits.substring(digits.length() - 3);
            String rest = digits.substring(0, digits.length() - 3);
            StringBuilder sb = new StringBuilder();
            int first = rest.length() % 2;
            int index = 0;
            if (first > 0) {
                sb.append(rest, 0, first);
                index = first;
            }
            while (index < rest.length()) {
                if (sb.length() > 0) sb.append(',');
                sb.append(rest, index, index + 2);
                index += 2;
            }
            sb.append(',').append(lastThree);
            grouped = sb.toString();
        }
        return negative ? "-" + grouped : grouped;
    }

    public static String rupees(long amount) {
        if (amount < 0L) {
            if (amount == Long.MIN_VALUE) return "-₹" + number(Long.MAX_VALUE) + "+1";
            return "-₹" + number(-amount);
        }
        return "₹" + number(amount);
    }

    public static String date(long epochMs) {
        return date(epochMs, TimeZone.getDefault());
    }

    public static String date(long epochMs, TimeZone timeZone) {
        return formatter("dd MMM yyyy", timeZone).format(new Date(epochMs));
    }

    public static String time(long epochMs) {
        return time(epochMs, TimeZone.getDefault());
    }

    public static String time(long epochMs, TimeZone timeZone) {
        String text = formatter("h:mm a", timeZone).format(new Date(epochMs));
        return text.toLowerCase(Locale.ENGLISH);
    }

    public static String dateTime(long epochMs) {
        return dateTime(epochMs, TimeZone.getDefault());
    }

    public static String dateTime(long epochMs, TimeZone timeZone) {
        return date(epochMs, timeZone) + ", " + time(epochMs, timeZone);
    }

    public static String monthLabel(long epochMs) {
        return monthLabel(epochMs, TimeZone.getDefault());
    }

    public static String monthLabel(long epochMs, TimeZone timeZone) {
        return formatter("MMMM yyyy", timeZone).format(new Date(epochMs));
    }

    public static String monthBadge(long epochMs) {
        return monthBadge(epochMs, TimeZone.getDefault());
    }

    public static String monthBadge(long epochMs, TimeZone timeZone) {
        return formatter("MMM", timeZone).format(new Date(epochMs)).toUpperCase(Locale.ENGLISH);
    }

    private static SimpleDateFormat formatter(String pattern, TimeZone timeZone) {
        SimpleDateFormat format = new SimpleDateFormat(pattern, Locale.ENGLISH);
        format.setTimeZone(timeZone == null ? TimeZone.getDefault() : timeZone);
        return format;
    }
}
