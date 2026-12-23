package dev.jason.gboardpatches.extension.showallemoji;

import android.content.SharedPreferences;

public final class GboardShowAllEmojiSettings {
    public static final String ENABLED = "pref_show_all_emoji_enabled";

    private GboardShowAllEmojiSettings() {
    }

    /** Some settings stores keep switches as text. */
    public static boolean enabled(SharedPreferences preferences) {
        Object value = preferences == null ? null : preferences.getAll().get(ENABLED);
        return Boolean.TRUE.equals(value)
                || (value instanceof String text && "true".equalsIgnoreCase(text));
    }
}
