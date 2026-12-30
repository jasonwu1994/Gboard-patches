package dev.jason.gboardpatches.extension.customsymbols;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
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

    static final class Group {
        private final String name;
        private final List<String> items;

        Group(String name, List<String> items) {
            this.name = name;
            this.items = items;
        }

        String name() { return name; }
        List<String> items() { return items; }
        String key() { return "user:" + name; }
    }
    final List<Group> groups = new ArrayList<>();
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

    static boolean validText(String value, int limit) {
        return value != null && value.length() <= limit && !value.isBlank()
                && value.codePoints().anyMatch(c -> !Character.isSpaceChar(c))
                && value.codePoints().noneMatch(c -> Character.isISOControl(c)
                        || (c >= Character.MIN_SURROGATE && c <= Character.MAX_SURROGATE));
    }

    public boolean enabled() { return enabled; }

    static List<String> tokens(String text) {
        LinkedHashSet<String> values = new LinkedHashSet<>();
        for (String item : text.trim().split("[\\s\\p{Z}]+")) {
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
        String label = name.trim();
        require(validText(label, 32));
        for (int i = 0; i < groups.size(); i++) {
            require(i == index || !groups.get(i).name.equals(label));
        }
        Group group = new Group(label, tokens(value));
        if (index == groups.size()) {
            require(groups.size() < MAX_GROUPS);
            groups.add(group);
        } else {
            groups.set(index, group);
        }
    }

    GboardCustomSymbolsConfig copy() {
        GboardCustomSymbolsConfig copy = defaults();
        copy.groups.addAll(groups);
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

    static GboardCustomSymbolsConfig parse(String source) throws JSONException {
        require(source.length() <= MAX_BYTES && source.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES);
        JSONTokener parser = new JSONTokener(source);
        JSONObject doc;
        try {
            doc = (JSONObject) parser.nextValue();
        } catch (StackOverflowError nestedTooDeep) {
            throw new JSONException("Too many nested groups");
        }
        require(parser.nextClean() == 0 && Integer.valueOf(1).equals(doc.get("version")));
        GboardCustomSymbolsConfig result = defaults();
        result.source = source;
        result.enabled = (Boolean) doc.get("enabled");
        result.columns = (Integer) doc.get("columns");
        require(result.columns >= 4 && result.columns <= 10);
        JSONArray groups = doc.getJSONArray("groups");
        require(groups.length() <= MAX_GROUPS);
        for (int i = 0; i < groups.length(); i++) {
            JSONObject group = groups.getJSONObject(i);
            result.add((String) group.get("name"), (String) group.get("symbols"));
        }
        // Older presets can contain an "order" for built-ins. Always use the stock dataset.
        return result;
    }

    String json() throws JSONException {
        JSONArray list = new JSONArray();
        for (Group group : groups) {
            list.put(new JSONObject().put("name", group.name)
                    .put("symbols", String.join(" ", group.items)));
        }
        String result = new JSONObject().put("version", 1).put("enabled", enabled)
                .put("columns", columns).put("groups", list).toString();
        require(result.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES);
        return result;
    }
}
