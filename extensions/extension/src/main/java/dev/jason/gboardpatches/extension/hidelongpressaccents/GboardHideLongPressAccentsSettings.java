package dev.jason.gboardpatches.extension.hidelongpressaccents;

import android.content.SharedPreferences;

import java.util.Map;

public final class GboardHideLongPressAccentsSettings {
    public static final String ENABLED = "pref_hide_long_press_accents_enabled";

    private GboardHideLongPressAccentsSettings() {
    }

    public static boolean enabled(SharedPreferences preferences) {
        if (preferences == null) {
            return false;
        }
        try {
            Map<String, ?> all = preferences.getAll();
            if (all == null) {
                return false;
            }
            Object value = all.get(ENABLED);
            return Boolean.TRUE.equals(value)
                    || (value instanceof String text && "true".equalsIgnoreCase(text));
        } catch (Throwable unavailable) {
            return false;
        }
    }
}
