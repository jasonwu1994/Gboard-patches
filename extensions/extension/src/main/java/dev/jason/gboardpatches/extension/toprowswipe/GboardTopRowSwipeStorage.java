package dev.jason.gboardpatches.extension.toprowswipe;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Shared persistent key-value storage codec and quota-enforced session for QuickJS scripts.
 * Uses canonical UTF-8 JSON object serialization so byte accounting matches persisted footprint.
 */
public final class GboardTopRowSwipeStorage {
    public static final int DEFAULT_LIMIT_BYTES = 64 * 1024;
    public static final int MIN_LIMIT_BYTES = 4 * 1024;
    public static final int MAX_LIMIT_BYTES = 1024 * 1024;
    public static final int MAX_KEY_COUNT = 256;
    public static final int MAX_KEY_UTF8_BYTES = 128;

    private GboardTopRowSwipeStorage() {
    }

    public static int sanitizeLimitBytes(int limitBytes) {
        if (limitBytes < MIN_LIMIT_BYTES) {
            return MIN_LIMIT_BYTES;
        }
        if (limitBytes > MAX_LIMIT_BYTES) {
            return MAX_LIMIT_BYTES;
        }
        return limitBytes;
    }

    private static final int MAX_JSON_DEPTH = 32;

    public static LinkedHashMap<String, String> parseJson(String json) {
        if (json == null || json.trim().isEmpty()) {
            return new LinkedHashMap<>();
        }
        try {
            return parseJsonStrict(json);
        } catch (RuntimeException ignored) {
            return new LinkedHashMap<>();
        }
    }

    /**
     * Strictly parses a storage JSON object, throwing {@link IllegalArgumentException} on
     * malformed syntax, non-object root, excessive nesting depth, or oversized keys.
     */
    public static LinkedHashMap<String, String> parseJsonStrict(String json) {
        LinkedHashMap<String, String> result = new LinkedHashMap<>();
        if (json == null || json.trim().isEmpty()) {
            return result;
        }
        Object parsed = new SimpleJsonParser(json).parse();
        if (!(parsed instanceof Map<?, ?> map)) {
            throw new IllegalArgumentException("Storage JSON root must be an object");
        }
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (entry.getKey() instanceof String key
                    && !key.isEmpty()
                    && key.getBytes(StandardCharsets.UTF_8).length <= MAX_KEY_UTF8_BYTES
                    && entry.getValue() instanceof String value) {
                result.put(key, value);
                if (result.size() >= MAX_KEY_COUNT) {
                    break;
                }
            }
        }
        return result;
    }

    public static String serializeJson(Map<String, String> entries) {
        if (entries == null || entries.isEmpty()) {
            return "{}";
        }
        StringBuilder builder = new StringBuilder();
        builder.append('{');
        boolean first = true;
        for (Map.Entry<String, String> entry : entries.entrySet()) {
            String key = entry.getKey();
            if (key == null || key.isEmpty()) {
                continue;
            }
            if (!first) {
                builder.append(',');
            }
            first = false;
            builder.append('"').append(escapeJson(key)).append("\":\"");
            builder.append(escapeJson(entry.getValue() != null ? entry.getValue() : ""));
            builder.append('"');
        }
        builder.append('}');
        return builder.toString();
    }

    public static int measureUsedBytes(Map<String, String> entries) {
        if (entries == null || entries.isEmpty()) {
            return 0;
        }
        return serializeJson(entries).getBytes(StandardCharsets.UTF_8).length;
    }

    public static int measureUsedBytes(String json) {
        return measureUsedBytes(parseJson(json));
    }

    /** Outcome of {@link #editEntry}. Only {@link #SAVED} changes the map. */
    public enum EditResult {
        SAVED,
        INVALID_KEY,
        DUPLICATE_KEY,
        OVER_LIMIT
    }

    /**
     * Replaces {@code originalKey} with {@code newKey}/{@code newValue}, keeping its position.
     * When the original key no longer exists the entry is appended. The map is changed only when
     * the result is {@link EditResult#SAVED}.
     */
    public static EditResult editEntry(LinkedHashMap<String, String> entries, String originalKey,
            String newKey, String newValue, int limitBytes) {
        if (entries == null) {
            return EditResult.INVALID_KEY;
        }
        String key = newKey != null ? newKey : "";
        if (key.isEmpty() || key.getBytes(StandardCharsets.UTF_8).length > MAX_KEY_UTF8_BYTES) {
            return EditResult.INVALID_KEY;
        }
        if (!key.equals(originalKey) && entries.containsKey(key)) {
            return EditResult.DUPLICATE_KEY;
        }
        String value = newValue != null ? newValue : "";
        LinkedHashMap<String, String> edited = new LinkedHashMap<>();
        boolean placed = false;
        for (Map.Entry<String, String> entry : entries.entrySet()) {
            if (entry.getKey().equals(originalKey)) {
                edited.put(key, value);
                placed = true;
            } else {
                edited.put(entry.getKey(), entry.getValue());
            }
        }
        if (!placed) {
            if (edited.size() >= MAX_KEY_COUNT) {
                return EditResult.OVER_LIMIT;
            }
            edited.put(key, value);
        }
        if (measureUsedBytes(edited) > sanitizeLimitBytes(limitBytes)) {
            return EditResult.OVER_LIMIT;
        }
        entries.clear();
        entries.putAll(edited);
        return EditResult.SAVED;
    }

    public static String escapeJson(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder(value.length());
        for (int index = 0; index < value.length(); index++) {
            char ch = value.charAt(index);
            switch (ch) {
                case '"':
                    builder.append("\\\"");
                    break;
                case '\\':
                    builder.append("\\\\");
                    break;
                case '\b':
                    builder.append("\\b");
                    break;
                case '\f':
                    builder.append("\\f");
                    break;
                case '\n':
                    builder.append("\\n");
                    break;
                case '\r':
                    builder.append("\\r");
                    break;
                case '\t':
                    builder.append("\\t");
                    break;
                default:
                    if (ch < 0x20 || ch == '\u2028' || ch == '\u2029') {
                        builder.append("\\u");
                        String hex = Integer.toHexString(ch);
                        for (int pad = hex.length(); pad < 4; pad++) {
                            builder.append('0');
                        }
                        builder.append(hex);
                    } else {
                        builder.append(ch);
                    }
                    break;
            }
        }
        return builder.toString();
    }

    /**
     * A script can be suspended across other scripts or manual edits. Only apply its own
     * changes to keys that still match the original snapshot. A clear is subject to the
     * same rule. Reject the whole merge if the latest quota would be exceeded.
     */
    public static String mergeChanges(String currentJson, Map<String, String> before,
            Map<String, String> after, int limitBytes) {
        LinkedHashMap<String, String> current = parseJsonStrict(currentJson);
        for (String key : before.keySet()) {
            if (!after.containsKey(key)) current.remove(key, before.get(key));
        }
        for (var entry : after.entrySet()) {
            String key = entry.getKey();
            String original = before.get(key);
            if (!entry.getValue().equals(original) && java.util.Objects.equals(original, current.get(key))) {
                current.put(key, entry.getValue());
            }
        }
        if (current.size() > MAX_KEY_COUNT || measureUsedBytes(current) > sanitizeLimitBytes(limitBytes)) {
            return null;
        }
        return serializeJson(current);
    }

    public static final class Session {
        private final LinkedHashMap<String, String> original;
        private final LinkedHashMap<String, String> entries;
        private final int limitBytes;
        private boolean dirty;

        public Session(String initialJson, int limitBytes) {
            this.entries = parseJson(initialJson);
            this.original = new LinkedHashMap<>(entries);
            this.limitBytes = sanitizeLimitBytes(limitBytes);
        }

        public synchronized String get(String key) {
            validateKeyForRead(key);
            return entries.get(key);
        }

        public synchronized void set(String key, String value) {
            validateKeyForWrite(key);
            String safeValue = value != null ? value : "";
            boolean existed = entries.containsKey(key);
            if (!existed && entries.size() >= MAX_KEY_COUNT) {
                throw new IllegalStateException(
                        "Storage key limit exceeded (max " + MAX_KEY_COUNT + " keys)");
            }
            String previous = entries.put(key, safeValue);
            int candidateBytes = measureUsedBytes(entries);
            if (candidateBytes > limitBytes) {
                if (existed) {
                    entries.put(key, previous);
                } else {
                    entries.remove(key);
                }
                throw new IllegalStateException(
                        "Storage quota exceeded (" + candidateBytes + " / " + limitBytes + " bytes)");
            }
            dirty = true;
        }

        public synchronized boolean remove(String key) {
            validateKeyForRead(key);
            if (entries.remove(key) != null) {
                dirty = true;
                return true;
            }
            return false;
        }

        public synchronized void clear() {
            if (!entries.isEmpty()) {
                entries.clear();
                dirty = true;
            }
        }

        public synchronized String[] keys() {
            return entries.keySet().toArray(new String[0]);
        }

        public synchronized int usedBytes() {
            return measureUsedBytes(entries);
        }

        public int limitBytes() {
            return limitBytes;
        }

        public synchronized int count() {
            return entries.size();
        }

        public synchronized boolean isDirty() {
            return dirty;
        }

        public synchronized String mergeInto(String current, int currentLimitBytes) {
            return mergeChanges(current, original, entries, currentLimitBytes);
        }

        // Send only changed entries across process boundaries, including the previous
        // values needed to detect conflicts. A missing new value denotes deletion.
        public synchronized String changedEntries(boolean previous) {
            var changed = new LinkedHashMap<String, String>();
            var other = previous ? entries : original;
            for (var entry : (previous ? original : entries).entrySet()) {
                if (!entry.getValue().equals(other.get(entry.getKey()))) {
                    changed.put(entry.getKey(), entry.getValue());
                }
            }
            return serializeJson(changed);
        }

        public synchronized String toJson() {
            return serializeJson(entries);
        }

        public synchronized Map<String, String> snapshot() {
            return Collections.unmodifiableMap(new LinkedHashMap<>(entries));
        }

        private static void validateKeyForRead(String key) {
            if (key == null || key.isEmpty()) {
                throw new IllegalArgumentException("Storage key must not be empty");
            }
        }

        private static void validateKeyForWrite(String key) {
            validateKeyForRead(key);
            int keyBytes = key.getBytes(StandardCharsets.UTF_8).length;
            if (keyBytes > MAX_KEY_UTF8_BYTES) {
                throw new IllegalArgumentException(
                        "Storage key exceeds " + MAX_KEY_UTF8_BYTES + " UTF-8 bytes");
            }
        }
    }

    static final class SimpleJsonParser {
        private final String text;
        private int position;

        SimpleJsonParser(String text) {
            this.text = text != null ? text : "";
        }

        Object parse() {
            Object value = parseValue();
            skipWhitespace();
            if (position != text.length()) {
                throw new IllegalArgumentException("Trailing JSON content");
            }
            return value;
        }

        private Object parseValue() {
            skipWhitespace();
            if (position >= text.length()) {
                throw new IllegalArgumentException("Unexpected end of JSON");
            }
            char ch = text.charAt(position);
            if (ch == '{') {
                return parseObject();
            }
            if (ch == '[') {
                return parseArray();
            }
            if (ch == '"') {
                return parseString();
            }
            if (ch == '-' || (ch >= '0' && ch <= '9')) {
                return parseNumber();
            }
            if (consumeLiteral("true")) {
                return Boolean.TRUE;
            }
            if (consumeLiteral("false")) {
                return Boolean.FALSE;
            }
            if (consumeLiteral("null")) {
                return null;
            }
            throw new IllegalArgumentException("Unexpected JSON token");
        }

        private int depth;

        private Map<String, Object> parseObject() {
            if (++depth > MAX_JSON_DEPTH) {
                throw new IllegalArgumentException("JSON nesting depth exceeded");
            }
            try {
                expect('{');
                LinkedHashMap<String, Object> map = new LinkedHashMap<>();
                skipWhitespace();
                if (consume('}')) {
                    return map;
                }
                while (true) {
                    skipWhitespace();
                    String key = parseString();
                    skipWhitespace();
                    expect(':');
                    map.put(key, parseValue());
                    skipWhitespace();
                    if (consume('}')) {
                        return map;
                    }
                    expect(',');
                }
            } finally {
                depth--;
            }
        }

        private List<Object> parseArray() {
            if (++depth > MAX_JSON_DEPTH) {
                throw new IllegalArgumentException("JSON nesting depth exceeded");
            }
            try {
                expect('[');
                List<Object> list = new ArrayList<>();
                skipWhitespace();
                if (consume(']')) {
                    return list;
                }
                while (true) {
                    list.add(parseValue());
                    skipWhitespace();
                    if (consume(']')) {
                        return list;
                    }
                    expect(',');
                }
            } finally {
                depth--;
            }
        }

        private String parseString() {
            expect('"');
            StringBuilder builder = new StringBuilder();
            while (position < text.length()) {
                char ch = text.charAt(position++);
                if (ch == '"') {
                    return builder.toString();
                }
                if (ch != '\\') {
                    builder.append(ch);
                    continue;
                }
                if (position >= text.length()) {
                    throw new IllegalArgumentException("Unterminated escape");
                }
                char esc = text.charAt(position++);
                switch (esc) {
                    case '"':
                    case '\\':
                    case '/':
                        builder.append(esc);
                        break;
                    case 'b':
                        builder.append('\b');
                        break;
                    case 'f':
                        builder.append('\f');
                        break;
                    case 'n':
                        builder.append('\n');
                        break;
                    case 'r':
                        builder.append('\r');
                        break;
                    case 't':
                        builder.append('\t');
                        break;
                    case 'u':
                        if (position + 4 > text.length()) {
                            throw new IllegalArgumentException("Incomplete unicode escape");
                        }
                        int code = 0;
                        for (int h = 0; h < 4; h++) {
                            int digit = Character.digit(text.charAt(position + h), 16);
                            if (digit < 0) {
                                throw new IllegalArgumentException("Invalid unicode escape");
                            }
                            code = (code << 4) | digit;
                        }
                        position += 4;
                        builder.append((char) code);
                        break;
                    default:
                        throw new IllegalArgumentException("Invalid escape");
                }
            }
            throw new IllegalArgumentException("Unterminated string");
        }

        private Number parseNumber() {
            int start = position;
            if (consume('-')) {
                // negative
            }
            while (position < text.length()) {
                char ch = text.charAt(position);
                if ((ch >= '0' && ch <= '9') || ch == '.' || ch == 'e' || ch == 'E'
                        || ch == '+' || ch == '-') {
                    position++;
                } else {
                    break;
                }
            }
            String token = text.substring(start, position);
            if (token.indexOf('.') >= 0 || token.indexOf('e') >= 0 || token.indexOf('E') >= 0) {
                return Double.valueOf(token);
            }
            return Long.valueOf(token);
        }

        private void skipWhitespace() {
            while (position < text.length()) {
                char ch = text.charAt(position);
                if (ch == ' ' || ch == '\n' || ch == '\r' || ch == '\t') {
                    position++;
                } else {
                    break;
                }
            }
        }

        private boolean consume(char expected) {
            if (position < text.length() && text.charAt(position) == expected) {
                position++;
                return true;
            }
            return false;
        }

        private boolean consumeLiteral(String literal) {
            if (text.startsWith(literal, position)) {
                position += literal.length();
                return true;
            }
            return false;
        }

        private void expect(char expected) {
            if (!consume(expected)) {
                throw new IllegalArgumentException("Expected " + expected);
            }
        }
    }
}
