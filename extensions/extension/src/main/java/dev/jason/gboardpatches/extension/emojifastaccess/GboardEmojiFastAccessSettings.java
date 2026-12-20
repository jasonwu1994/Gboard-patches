package dev.jason.gboardpatches.extension.emojifastaccess;

import android.content.Context;
import android.content.SharedPreferences;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;

public final class GboardEmojiFastAccessSettings {
    public static final String PREF_KEY_ENABLED = "pref_emoji_fast_access_all_apps_enabled";
    // Selecting the patch is the opt-in; the toggle lets the user turn it back off.
    public static final boolean DEFAULT_ENABLED = true;

    private GboardEmojiFastAccessSettings() {}

    public static boolean readEnabled(SharedPreferences preferences) {
        if (preferences == null) return DEFAULT_ENABLED;
        Object value = preferences.getAll().get(PREF_KEY_ENABLED);
        if (value instanceof Boolean flag) return flag;
        if (value instanceof String text) {
            if ("true".equalsIgnoreCase(text)) return true;
            if ("false".equalsIgnoreCase(text)) return false;
        }
        return DEFAULT_ENABLED;
    }

    /** Settings-UI read; {@code null} when the settings store is unavailable. */
    public static Boolean read(Context context) {
        try {
            SharedPreferences preferences = GboardPatchesSettings.preferencesOrNull(context);
            return preferences == null ? null : readEnabled(preferences);
        } catch (Throwable unavailable) { return null; }
    }

    public static boolean write(Context context, boolean enabled) {
        try {
            SharedPreferences preferences = GboardPatchesSettings.preferencesOrNull(context);
            return preferences != null
                    && preferences.edit().putBoolean(PREF_KEY_ENABLED, enabled).commit();
        } catch (Throwable unavailable) { return false; }
    }
}
