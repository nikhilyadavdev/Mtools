package com.nikhilyadav.passbookmaker.cash;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Versioned JSON encoder/decoder for CashStoreData. Dependency-free so the
 * same code is exercised by the pure-Java tests and Android file storage.
 */
public final class CashCodec {
    private static final int VERSION = 1;

    private CashCodec() {
    }

    public static String encode(CashStoreData data) {
        CashStoreData safe = data == null ? new CashStoreData() : data;
        StringBuilder sb = new StringBuilder(512);
        sb.append("{\"version\":").append(VERSION);
        sb.append(",\"paymentApps\":[");
        boolean first = true;
        for (String app : safe.paymentApps()) {
            if (!first) sb.append(',');
            first = false;
            writeString(sb, app);
        }
        sb.append("],\"draftEditingId\":");
        if (safe.draftEditingId() == null) {
            sb.append("null");
        } else {
            writeString(sb, safe.draftEditingId());
        }
        sb.append(",\"draft\":");
        appendCount(sb, safe.draft());
        sb.append(",\"receipts\":[");
        first = true;
        for (Receipt receipt : safe.receipts()) {
            if (!first) sb.append(',');
            first = false;
            sb.append("{\"id\":");
            writeString(sb, receipt.id());
            sb.append(",\"number\":").append(receipt.number());
            sb.append(",\"createdAt\":").append(receipt.createdAt());
            sb.append(",\"updatedAt\":").append(receipt.updatedAt());
            sb.append(',');
            appendCountFields(sb, receipt.count());
            sb.append('}');
        }
        sb.append("]}");
        return sb.toString();
    }

    public static CashStoreData decode(String json) {
        if (json == null || json.trim().isEmpty()) return new CashStoreData();
        Object parsed;
        try {
            parsed = new JsonParser(json).parse();
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Invalid cash data JSON", e);
        }
        Map<String, Object> root = asObject(parsed, "root");
        Object versionValue = root.get("version");
        if (versionValue != null) {
            if (!(versionValue instanceof Long)) {
                throw new IllegalArgumentException("Invalid cash data version");
            }
            long version = (Long) versionValue;
            if (version != VERSION) {
                throw new IllegalArgumentException("Unsupported cash data version: " + version);
            }
        }

        List<String> apps = new ArrayList<String>();
        Object appsValue = root.get("paymentApps");
        if (appsValue != null) {
            List<Object> appList = asArray(appsValue, "paymentApps");
            for (Object item : appList) {
                if (!(item instanceof String)) {
                    throw new IllegalArgumentException("Payment app name must be a string");
                }
                apps.add((String) item);
            }
        }

        String editingId = null;
        Object editingValue = root.get("draftEditingId");
        if (editingValue != null) {
            if (!(editingValue instanceof String)) {
                throw new IllegalArgumentException("draftEditingId must be a string or null");
            }
            editingId = (String) editingValue;
        }

        CashCount draft = new CashCount();
        Object draftValue = root.get("draft");
        if (draftValue != null) {
            draft = decodeCount(asObject(draftValue, "draft"));
        }

        List<Receipt> receipts = new ArrayList<Receipt>();
        Object receiptsValue = root.get("receipts");
        if (receiptsValue != null) {
            List<Object> receiptList = asArray(receiptsValue, "receipts");
            for (Object item : receiptList) {
                Map<String, Object> obj = asObject(item, "receipt");
                String id = requireString(obj, "id");
                long number = requireLong(obj, "number");
                if (number <= 0L || number > Integer.MAX_VALUE) {
                    throw new IllegalArgumentException("Invalid receipt number");
                }
                long createdAt = requireLong(obj, "createdAt");
                long updatedAt = requireLong(obj, "updatedAt");
                if (createdAt <= 0L || updatedAt <= 0L) {
                    throw new IllegalArgumentException("Invalid receipt timestamp");
                }
                CashCount count = decodeCount(obj);
                receipts.add(new Receipt(id, (int) number, createdAt, updatedAt, count));
            }
        }
        return new CashStoreData(apps, receipts, draft, editingId);
    }

    private static void appendCount(StringBuilder sb, CashCount count) {
        sb.append('{');
        appendCountFields(sb, count);
        sb.append('}');
    }

    private static void appendCountFields(StringBuilder sb, CashCount count) {
        sb.append("\"quantities\":[");
        long[] quantities = count.quantities();
        for (int i = 0; i < quantities.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(quantities[i]);
        }
        sb.append("],\"payments\":{");
        boolean first = true;
        for (Map.Entry<String, Long> entry : count.payments().entrySet()) {
            Long value = entry.getValue();
            if (value == null || value <= 0L) continue;
            if (!first) sb.append(',');
            first = false;
            writeString(sb, entry.getKey());
            sb.append(':').append(value);
        }
        sb.append('}');
    }

    private static CashCount decodeCount(Map<String, Object> obj) {
        CashCount count = new CashCount();
        Object quantitiesValue = obj.get("quantities");
        if (quantitiesValue != null) {
            List<Object> list = asArray(quantitiesValue, "quantities");
            if (list.size() != Denomination.COUNT) {
                throw new IllegalArgumentException("Expected " + Denomination.COUNT + " quantities");
            }
            Denomination[] denominations = Denomination.values();
            for (int i = 0; i < denominations.length; i++) {
                Object item = list.get(i);
                if (!(item instanceof Long)) {
                    throw new IllegalArgumentException("Quantity must be an integer");
                }
                long quantity = (Long) item;
                if (quantity < 0L) throw new IllegalArgumentException("Quantity must be non-negative");
                count.setQuantity(denominations[i], quantity);
            }
        }
        Object paymentsValue = obj.get("payments");
        if (paymentsValue != null) {
            Map<String, Object> payments = asObject(paymentsValue, "payments");
            for (Map.Entry<String, Object> entry : payments.entrySet()) {
                Object value = entry.getValue();
                if (!(value instanceof Long)) {
                    throw new IllegalArgumentException("Payment amount must be an integer");
                }
                long amount = (Long) value;
                if (amount < 0L) throw new IllegalArgumentException("Payment amount must be non-negative");
                if (amount > 0L) count.setPayment(entry.getKey(), amount);
            }
        }
        return count;
    }

    private static String requireString(Map<String, Object> obj, String key) {
        Object value = obj.get(key);
        if (!(value instanceof String) || ((String) value).trim().isEmpty()) {
            throw new IllegalArgumentException("Missing or invalid " + key);
        }
        return (String) value;
    }

    private static long requireLong(Map<String, Object> obj, String key) {
        Object value = obj.get(key);
        if (!(value instanceof Long)) {
            throw new IllegalArgumentException("Missing or invalid " + key);
        }
        return (Long) value;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asObject(Object value, String label) {
        if (!(value instanceof Map)) {
            throw new IllegalArgumentException(label + " must be an object");
        }
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    private static List<Object> asArray(Object value, String label) {
        if (!(value instanceof List)) {
            throw new IllegalArgumentException(label + " must be an array");
        }
        return (List<Object>) value;
    }

    private static void writeString(StringBuilder sb, String value) {
        sb.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"':
                    sb.append("\\\"");
                    break;
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\b':
                    sb.append("\\b");
                    break;
                case '\f':
                    sb.append("\\f");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                    break;
            }
        }
        sb.append('"');
    }

    /** Tiny strict JSON parser for objects, arrays, strings, integers, booleans and null. */
    private static final class JsonParser {
        private final String text;
        private int index;

        JsonParser(String text) {
            this.text = text;
        }

        Object parse() {
            skipWhitespace();
            Object value = parseValue();
            skipWhitespace();
            if (index != text.length()) throw error("Unexpected trailing content");
            return value;
        }

        private Object parseValue() {
            skipWhitespace();
            if (index >= text.length()) throw error("Unexpected end of input");
            char c = text.charAt(index);
            if (c == '{') return parseObject();
            if (c == '[') return parseArray();
            if (c == '"') return parseString();
            if (c == 't') {
                expectWord("true");
                return Boolean.TRUE;
            }
            if (c == 'f') {
                expectWord("false");
                return Boolean.FALSE;
            }
            if (c == 'n') {
                expectWord("null");
                return null;
            }
            if (c == '-' || (c >= '0' && c <= '9')) return parseInteger();
            throw error("Unexpected character");
        }

        private Map<String, Object> parseObject() {
            expectChar('{');
            Map<String, Object> map = new LinkedHashMap<String, Object>();
            skipWhitespace();
            if (peek('}')) {
                index++;
                return map;
            }
            while (true) {
                skipWhitespace();
                if (!peek('"')) throw error("Expected object key");
                String key = parseString();
                skipWhitespace();
                expectChar(':');
                Object value = parseValue();
                if (map.containsKey(key)) throw error("Duplicate key");
                map.put(key, value);
                skipWhitespace();
                if (peek(',')) {
                    index++;
                    continue;
                }
                if (peek('}')) {
                    index++;
                    return map;
                }
                throw error("Expected comma or closing brace");
            }
        }

        private List<Object> parseArray() {
            expectChar('[');
            List<Object> list = new ArrayList<Object>();
            skipWhitespace();
            if (peek(']')) {
                index++;
                return list;
            }
            while (true) {
                list.add(parseValue());
                skipWhitespace();
                if (peek(',')) {
                    index++;
                    continue;
                }
                if (peek(']')) {
                    index++;
                    return list;
                }
                throw error("Expected comma or closing bracket");
            }
        }

        private String parseString() {
            expectChar('"');
            StringBuilder sb = new StringBuilder();
            while (index < text.length()) {
                char c = text.charAt(index++);
                if (c == '"') return sb.toString();
                if (c == '\\') {
                    if (index >= text.length()) throw error("Bad escape");
                    char escape = text.charAt(index++);
                    switch (escape) {
                        case '"':
                            sb.append('"');
                            break;
                        case '\\':
                            sb.append('\\');
                            break;
                        case '/':
                            sb.append('/');
                            break;
                        case 'b':
                            sb.append('\b');
                            break;
                        case 'f':
                            sb.append('\f');
                            break;
                        case 'n':
                            sb.append('\n');
                            break;
                        case 'r':
                            sb.append('\r');
                            break;
                        case 't':
                            sb.append('\t');
                            break;
                        case 'u':
                            if (index + 4 > text.length()) throw error("Bad unicode escape");
                            String hex = text.substring(index, index + 4);
                            try {
                                sb.append((char) Integer.parseInt(hex, 16));
                            } catch (NumberFormatException e) {
                                throw error("Bad unicode escape");
                            }
                            index += 4;
                            break;
                        default:
                            throw error("Bad escape");
                    }
                } else {
                    if (c < 0x20) throw error("Control character in string");
                    sb.append(c);
                }
            }
            throw error("Unterminated string");
        }

        private Long parseInteger() {
            int start = index;
            if (peek('-')) index++;
            if (index >= text.length()) throw error("Bad number");
            char first = text.charAt(index);
            if (first == '0') {
                index++;
                if (index < text.length() && isDigit(text.charAt(index))) {
                    throw error("Leading zero");
                }
            } else if (first >= '1' && first <= '9') {
                index++;
                while (index < text.length() && isDigit(text.charAt(index))) index++;
            } else {
                throw error("Bad number");
            }
            if (index < text.length()) {
                char next = text.charAt(index);
                if (next == '.' || next == 'e' || next == 'E') {
                    throw error("Only integer numbers supported");
                }
            }
            try {
                return Long.parseLong(text.substring(start, index));
            } catch (NumberFormatException e) {
                throw error("Number out of range");
            }
        }

        private void expectWord(String word) {
            if (!text.startsWith(word, index)) throw error("Expected " + word);
            index += word.length();
        }

        private void expectChar(char expected) {
            skipWhitespace();
            if (index >= text.length() || text.charAt(index) != expected) {
                throw error("Expected " + expected);
            }
            index++;
        }

        private boolean peek(char expected) {
            return index < text.length() && text.charAt(index) == expected;
        }

        private void skipWhitespace() {
            while (index < text.length()) {
                char c = text.charAt(index);
                if (c == ' ' || c == '\n' || c == '\r' || c == '\t') {
                    index++;
                } else {
                    break;
                }
            }
        }

        private static boolean isDigit(char c) {
            return c >= '0' && c <= '9';
        }

        private IllegalArgumentException error(String message) {
            return new IllegalArgumentException(message + " at " + index);
        }
    }
}
