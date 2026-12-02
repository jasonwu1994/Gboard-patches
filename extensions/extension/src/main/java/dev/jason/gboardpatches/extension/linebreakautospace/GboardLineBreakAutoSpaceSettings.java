package dev.jason.gboardpatches.extension.linebreakautospace;

import android.content.SharedPreferences;

public final class GboardLineBreakAutoSpaceSettings {
    public static final String ENABLED = "pref_line_break_auto_space_enabled";

    private GboardLineBreakAutoSpaceSettings() {}

    public static boolean enabled(SharedPreferences preferences) {
        if (preferences == null) return false;
        Object value = preferences.getAll().get(ENABLED);
        return Boolean.TRUE.equals(value) || "true".equals(value);
    }
}
