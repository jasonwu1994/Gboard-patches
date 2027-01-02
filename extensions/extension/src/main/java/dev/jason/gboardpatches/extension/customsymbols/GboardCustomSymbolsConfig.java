package dev.jason.gboardpatches.extension.customsymbols;

import android.content.SharedPreferences;
import android.icu.lang.UCharacter;
import android.icu.lang.UProperty;
import android.util.JsonReader;
import android.util.JsonToken;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/** One ordered document, with no history or editor contents in an exported preset. */
public final class GboardCustomSymbolsConfig {
    static final String KEY = "pref_custom_symbols_layout";
    static final int MAX_BYTES = 48 * 1024;
    static final int MAX_GROUPS = 32;
    static final int MAX_ITEMS = 256;
    static final String GROUP_PREFIX = "user:";

    static final class Group {
        private final String name;
        private final List<String> items;

        Group(String name, List<String> items) {
            this.name = name;
            this.items = items;
        }

        String name() { return name; }
        List<String> items() { return items; }
        String key() { return GROUP_PREFIX + name; }
    }
    final List<Group> groups = new ArrayList<>();
    // One name per input value, including when reached through history or favorites.
    private final LinkedHashMap<String, String> labels = new LinkedHashMap<>();
    private static final java.util.regex.Pattern SEPARATORS =
            java.util.regex.Pattern.compile("[\\s\\p{Z}]+");
    private Object source;
    private boolean readable = true;
    int columns = 8;
    boolean enabled = true;

    private GboardCustomSymbolsConfig() {}

    static GboardCustomSymbolsConfig defaults() { return new GboardCustomSymbolsConfig(); }

    public static GboardCustomSymbolsConfig read(SharedPreferences prefs) {
        Object stored = prefs.getAll().get(KEY);
        if (stored == null) return defaults();
        if (stored instanceof String value) {
            try {
                return parse(value);
            } catch (Exception malformed) {
                // Preserve the damaged document until a confirmed import replaces it.
            }
        }
        var fallback = defaults();
        fallback.enabled = false;
        fallback.readable = false;
        fallback.source = stored;
        return fallback;
    }

    boolean readable() { return readable; }

    private static boolean validText(String value, int limit) {
        return value != null && value.length() <= limit && !value.isBlank()
                && value.codePoints().anyMatch(c -> !Character.isSpaceChar(c))
                && value.codePoints().noneMatch(c -> Character.isISOControl(c) || c == 0x2028 || c == 0x2029
                        || (c >= Character.MIN_SURROGATE && c <= Character.MAX_SURROGATE));
    }

    private static boolean hasVisibleText(String value) {
        return value.codePoints().anyMatch(c -> !Character.isSpaceChar(c)
                && Character.getType(c) != Character.FORMAT
                && !UCharacter.hasBinaryProperty(c, UProperty.DEFAULT_IGNORABLE_CODE_POINT));
    }

    // An explicit space is a key. Group names and labels still need visible text.
    static boolean validSymbol(String value) {
        if (value == null || value.isEmpty() || value.length() > 64) return false;
        if (value.length() == 1 && Character.getType(value.charAt(0)) == Character.SPACE_SEPARATOR) {
            return true;
        }
        return validText(value, 64);
    }

    public boolean enabled() { return enabled; }

    static List<String> tokens(String text) {
        require(text.length() <= MAX_BYTES);
        LinkedHashSet<String> values = new LinkedHashSet<>();
        for (String item : SEPARATORS.split(text)) {
            if (!item.isEmpty()) {
                require(validText(item, 64));
                values.add(item);
            }
        }
        require(!values.isEmpty() && values.size() <= MAX_ITEMS);
        return List.copyOf(values);
    }

    void add(String name, String value) { edit(groups.size(), name, value); }

    void edit(int index, String name, String value) {
        edit(index, name, tokens(value));
    }

    void edit(int index, String name, List<String> values) {
        require(!values.isEmpty() && values.size() <= MAX_ITEMS);
        require(new LinkedHashSet<>(values).size() == values.size());
        for (String value : values) require(validSymbol(value));
        String label = name.trim();
        require(validText(label, 32) && hasVisibleText(label));
        for (int i = 0; i < groups.size(); i++) {
            require(i == index || !groups.get(i).name.equals(label));
        }
        Group group = new Group(label, List.copyOf(values));
        if (index == groups.size()) {
            require(groups.size() < MAX_GROUPS);
            groups.add(group);
        } else {
            groups.set(index, group);
        }
    }

    String label(String value) { return labels.getOrDefault(value, ""); }

    String display(String value) {
        String label = label(value);
        return label.isEmpty() ? defaultDisplay(value) : label;
    }

    static String defaultDisplay(String value) {
        // Match the entire value so a joiner in a compound emoji stays untouched.
        return switch (value) {
            case " " -> "SP";
            case "\u00a0" -> "NBSP";
            case "\u200b" -> "ZWSP";
            case "\u200c" -> "ZWNJ";
            case "\u200d" -> "ZWJ";
            case "\u200e" -> "LRM";
            case "\u200f" -> "RLM";
            case "\u202f" -> "NNBSP";
            case "\u2060" -> "WJ";
            case "\u3000" -> "IDSP";
            case "\ufeff" -> "BOM";
            default -> hasVisibleText(value) ? value : codePoints(value);
        };
    }

    static String codePoints(String value) {
        var codes = new java.util.StringJoiner(" ");
        for (int offset = 0; offset < value.length();) {
            int point = value.codePointAt(offset);
            String hex = Integer.toHexString(point).toUpperCase(java.util.Locale.ROOT);
            codes.add("U+" + "0000".substring(Math.min(4, hex.length())) + hex);
            offset += Character.charCount(point);
        }
        return codes.toString();
    }

    void setLabel(String value, String label) {
        require(validSymbol(value));
        if (label.isEmpty()) {
            labels.remove(value);
        } else {
            require(validText(label, 32) && hasVisibleText(label));
            labels.put(value, label);
        }
    }

    private LinkedHashSet<String> allValues() {
        var values = new LinkedHashSet<String>();
        for (Group group : groups) values.addAll(group.items);
        return values;
    }

    GboardCustomSymbolsConfig copy() {
        GboardCustomSymbolsConfig copy = defaults();
        copy.groups.addAll(groups);
        copy.labels.putAll(labels);
        copy.enabled = enabled;
        copy.columns = columns;
        return copy;
    }

    GboardCustomSymbolsConfig withGroupOrder(List<String> names) {
        var remaining = new java.util.HashMap<String, Group>();
        for (Group group : groups) remaining.put(group.name, group);
        var updated = copy();
        updated.groups.clear();
        for (String name : names) {
            Group group = remaining.remove(name);
            require(group != null);
            updated.groups.add(group);
        }
        require(remaining.isEmpty());
        return updated;
    }

    List<String> symbols(String key) {
        for (Group group : groups) {
            if (group.key().equals(key)) return group.items;
        }
        return GboardCustomSymbolsDataset.symbolsFor(key);
    }

    void reorder(String key, int from, int to) {
        for (int i = 0; i < groups.size(); i++) {
            Group group = groups.get(i);
            if (!group.key().equals(key)) continue;
            int count = group.items.size();
            require(from >= 0 && from < count && to >= 0 && to < count);
            var moved = new ArrayList<>(group.items);
            moved.add(to, moved.remove(from));
            groups.set(i, new Group(group.name, List.copyOf(moved)));
            return;
        }
        throw new IllegalArgumentException("Only custom groups have a writable preset order");
    }

    /** Apply a drag to the most recent settings without overwriting another editor's changes. */
    public static boolean persistMove(SharedPreferences prefs, String key,
            List<String> expected, int from, int to) {
        return persistMove(prefs, key, expected, from, to, () -> true);
    }

    public static synchronized boolean persistMove(SharedPreferences prefs, String key,
            List<String> expected, int from, int to, BooleanSupplier sync) {
        if (prefs == null || expected == null || expected.isEmpty()) return false;
        try {
            String raw = prefs.getString(KEY, null);
            var current = raw == null ? defaults() : parse(raw);
            if (!current.enabled || !current.symbols(key).equals(expected)) return false;
            var next = current.copy();
            next.reorder(key, from, to);
            return current.save(prefs, next, sync);
        } catch (Throwable badOrder) {
            return false;
        }
    }

    // A preview drag can finish after the settings page has refreshed. Merge only an
    // item permutation. A concurrent import, rename or column change still conflicts.
    boolean saveColumns(SharedPreferences prefs, int count, BooleanSupplier sync) throws JSONException {
        if (!readable || count < 4 || count > 10) return false;
        synchronized (GboardCustomSymbolsConfig.class) {
            var current = read(prefs);
            if (!current.readable || enabled != current.enabled || columns != current.columns
                    || !labels.equals(current.labels) || groups.size() != current.groups.size()) return false;
            for (int i = 0; i < groups.size(); i++) {
                Group previous = groups.get(i);
                Group latest = current.groups.get(i);
                if (!previous.name.equals(latest.name) || previous.items.size() != latest.items.size()
                        || !new LinkedHashSet<>(previous.items).containsAll(latest.items)) return false;
            }
            var updated = current.copy();
            updated.columns = count;
            return current.save(prefs, updated, sync);
        }
    }

    // Settings and panel writes share one compare-and-set boundary. A failed commit can
    // still change the in-memory preferences, so restore only our own attempted value.
    boolean save(SharedPreferences prefs, GboardCustomSymbolsConfig updated, BooleanSupplier sync)
            throws JSONException {
        // Only a parsed replacement may repair an unreadable layout.
        if (!readable && (updated.source == null || !updated.readable)) return false;
        String next = updated.json();
        synchronized (GboardCustomSymbolsConfig.class) {
            if (!Objects.equals(source, prefs.getAll().get(KEY))) return false;
            try {
                if (prefs.edit().putString(KEY, next).commit() && sync.getAsBoolean()) return true;
            } catch (Throwable ignored) {
                // The local write or its mirror failed.
            }
            try {
                if (next.equals(prefs.getAll().get(KEY))
                        && (!restoreSource(prefs.edit()) || !sync.getAsBoolean())) {
                    android.util.Log.w("CustomSymbols", "Layout rollback could not be confirmed");
                }
            } catch (Throwable failure) {
                try { android.util.Log.w("CustomSymbols", "Layout rollback failed"); }
                catch (Throwable ignored) { }
            }
            return false;
        }
    }

    /** Preserve even a mistyped preference if an explicit repair fails to synchronize. */
    @SuppressWarnings("unchecked")
    private boolean restoreSource(SharedPreferences.Editor editor) {
        if (source == null) editor.remove(KEY);
        else if (source instanceof String text) editor.putString(KEY, text);
        else if (source instanceof Boolean value) editor.putBoolean(KEY, value);
        else if (source instanceof Integer value) editor.putInt(KEY, value);
        else if (source instanceof Long value) editor.putLong(KEY, value);
        else if (source instanceof Float value) editor.putFloat(KEY, value);
        else if (source instanceof java.util.Set<?>) editor.putStringSet(KEY, (java.util.Set<String>) source);
        else return false;
        return editor.commit();
    }

    private static void require(boolean valid) {
        if (!valid) throw new IllegalArgumentException("Invalid symbol configuration");
    }

    // Read the schema as a stream so duplicate keys cannot overwrite one another before
    // validation. The version field can follow the groups, including in older exports.
    static GboardCustomSymbolsConfig parse(String source) throws JSONException {
        require(source.length() <= MAX_BYTES && source.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES);
        var result = defaults();
        var fields = new LinkedHashSet<String>();
        int version = 0;
        int groupVersion = 0;
        try (var reader = new JsonReader(new StringReader(source))) {
            reader.beginObject();
            while (reader.hasNext()) {
                String key = reader.nextName();
                require(fields.add(key));
                switch (key) {
                    case "version" -> version = integer(reader);
                    case "enabled" -> result.enabled = reader.nextBoolean();
                    case "columns" -> result.columns = integer(reader);
                    case "groups" -> {
                        reader.beginArray();
                        while (reader.hasNext()) {
                            int format = result.readGroup(reader);
                            require(groupVersion == 0 || groupVersion == format);
                            groupVersion = format;
                        }
                        reader.endArray();
                    }
                    case "labels" -> result.readLabels(reader);
                    default -> reader.skipValue(); // Includes legacy built-in ordering.
                }
            }
            reader.endObject();
            require(reader.peek() == JsonToken.END_DOCUMENT);
        } catch (IOException | IllegalStateException malformed) {
            throw new JSONException("Invalid symbol document");
        }
        require(fields.containsAll(List.of("enabled", "columns", "groups")));
        require(result.columns >= 4 && result.columns <= 10);
        require(version == 1 || version == 2);
        require(groupVersion == 0 || version == groupVersion);
        require(version == 2 || !fields.contains("labels"));
        require(result.allValues().containsAll(result.labels.keySet()));
        result.source = source;
        return result;
    }

    private static int integer(JsonReader reader) throws IOException {
        require(reader.peek() == JsonToken.NUMBER);
        return Integer.parseInt(reader.nextString());
    }

    private static String string(JsonReader reader) throws IOException {
        require(reader.peek() == JsonToken.STRING);
        return reader.nextString();
    }

    private int readGroup(JsonReader reader) throws IOException {
        require(groups.size() < MAX_GROUPS);
        String name = null;
        List<String> items = null;
        int version = 0;
        reader.beginObject();
        while (reader.hasNext()) {
            switch (reader.nextName()) {
                case "name" -> {
                    require(name == null);
                    name = string(reader);
                }
                case "symbols" -> {
                    require(items == null);
                    version = 1;
                    items = tokens(string(reader));
                }
                case "items" -> {
                    require(items == null);
                    version = 2;
                    items = new ArrayList<>();
                    reader.beginArray();
                    while (reader.hasNext()) {
                        require(items.size() < MAX_ITEMS);
                        items.add(string(reader));
                    }
                    reader.endArray();
                }
                default -> reader.skipValue();
            }
        }
        reader.endObject();
        require(name != null && items != null);
        edit(groups.size(), name, items);
        return version;
    }

    private void readLabels(JsonReader reader) throws IOException {
        reader.beginObject();
        while (reader.hasNext()) {
            String key = reader.nextName();
            String label = string(reader);
            require(!labels.containsKey(key) && !label.isEmpty());
            setLabel(key, label);
        }
        reader.endObject();
    }

    String json() throws JSONException {
        var values = allValues();
        var usedLabels = new LinkedHashMap<>(labels);
        usedLabels.keySet().retainAll(values);
        boolean structured = !usedLabels.isEmpty()
                || values.stream().anyMatch(value -> SEPARATORS.matcher(value).find());
        JSONArray list = new JSONArray();
        for (Group group : groups) {
            JSONObject entry = new JSONObject().put("name", group.name);
            if (structured) entry.put("items", new JSONArray(group.items));
            else entry.put("symbols", String.join(" ", group.items));
            list.put(entry);
        }
        JSONObject doc = new JSONObject().put("version", structured ? 2 : 1).put("enabled", enabled)
                .put("columns", columns).put("groups", list);
        if (!usedLabels.isEmpty()) doc.put("labels", new JSONObject(usedLabels));
        String result = doc.toString();
        require(result.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES);
        return result;
    }
}
