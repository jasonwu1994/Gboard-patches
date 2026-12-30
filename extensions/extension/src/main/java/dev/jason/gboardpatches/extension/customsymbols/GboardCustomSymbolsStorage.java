package dev.jason.gboardpatches.extension.customsymbols;

import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** Keep the original history encoding so an existing install or portable backup opens directly. */
public final class GboardCustomSymbolsStorage {
    public static final String FILE = "gboardpatches_gboard_symbol_recents";
    public static final String RECENTS = "jasondev_symbol_recents";
    public static final String LAST = "jasondev_symbol_last_category";
    public static final String FAVORITES = "symbol_favorites";
    public static final String PIN = "symbol_pinned";
    private static final String SEPARATOR = "\u0001";
    private static final int HISTORY_LIMIT = 48;
    private static final int FAVORITE_LIMIT = 512;
    private final SharedPreferences preferences;
    private final Runnable publish;

    public GboardCustomSymbolsStorage(SharedPreferences preferences, Runnable publish) {
        this.preferences = preferences;
        this.publish = publish;
    }

    private String read(String key) {
        Object value = preferences.getAll().get(key);
        return value instanceof String text ? text : "";
    }

    private List<String> items(String key, int max) {
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        for (String item : read(key).split(SEPARATOR)) {
            if (GboardCustomSymbolsConfig.validText(item, 64)) unique.add(item);
            if (unique.size() == max) break;
        }
        return new ArrayList<>(unique);
    }

    private void save(String key, String value) {
        preferences.edit().putString(key, value).apply();
        publish.run();
    }

    public List<String> recents() { return items(RECENTS, HISTORY_LIMIT); }
    public List<String> favorites() { return items(FAVORITES, FAVORITE_LIMIT); }
    public String last() { return read(LAST); }
    public boolean pinned() { return !"false".equals(read(PIN)); }
    public void pin(boolean pinned) { save(PIN, Boolean.toString(pinned)); }

    public void remember(String category) {
        if (!"RECENTS".equals(category) && !category.equals(last())) save(LAST, category);
    }

    public void record(String symbol) {
        if (!GboardCustomSymbolsConfig.validText(symbol, 64)) return;
        List<String> recent = recents();
        if (!recent.isEmpty() && recent.get(0).equals(symbol)) return;
        recent.remove(symbol);
        recent.add(0, symbol);
        if (recent.size() > HISTORY_LIMIT) recent.remove(HISTORY_LIMIT);
        save(RECENTS, String.join(SEPARATOR, recent));
    }

    boolean moveFavorite(List<String> expected, int from, int to) {
        List<String> items = favorites();
        if (!items.equals(expected) || from < 0 || to < 0
                || from >= items.size() || to >= items.size()) return false;
        items.add(to, items.remove(from));
        save(FAVORITES, String.join(SEPARATOR, items));
        return true;
    }

    public boolean favorite(String symbol) {
        if (!GboardCustomSymbolsConfig.validText(symbol, 64)) return false;
        List<String> favorites = favorites();
        if (!favorites.remove(symbol)) {
            if (favorites.size() >= FAVORITE_LIMIT) return false;
            favorites.add(0, symbol);
        }
        save(FAVORITES, String.join(SEPARATOR, favorites));
        return true;
    }
}
