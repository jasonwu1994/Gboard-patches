package dev.jason.gboardpatches.extension.hidelongpressaccents;

import android.content.SharedPreferences;

import java.util.Map;

public final class GboardHideLongPressAccentsSettings {
    public static final String ENABLED = "pref_hide_long_press_accents_enabled";
    public static final String KEPT_CHARS = "pref_hide_long_press_accents_kept_chars";

    public static final class Snapshot {
        public static final Snapshot DISABLED = new Snapshot(false, "");

        public final boolean enabled;
        public final String keptChars;

        public Snapshot(boolean enabled, String keptChars) {
            this.enabled = enabled;
            this.keptChars = keptChars == null ? "" : keptChars;
        }
    }

    private GboardHideLongPressAccentsSettings() {
    }

    public static boolean enabled(SharedPreferences preferences) {
        return snapshot(preferences).enabled;
    }

    public static String keptChars(SharedPreferences preferences) {
        return snapshot(preferences).keptChars;
    }

    public static Snapshot snapshot(SharedPreferences preferences) {
        if (preferences == null) {
            return Snapshot.DISABLED;
        }
        try {
            Map<String, ?> all = preferences.getAll();
            if (all == null) {
                return Snapshot.DISABLED;
            }
            Object rawEnabled = all.get(ENABLED);
            boolean isEnabled = Boolean.TRUE.equals(rawEnabled)
                    || (rawEnabled instanceof String text && "true".equalsIgnoreCase(text));
            Object rawKept = all.get(KEPT_CHARS);
            String kept = rawKept instanceof String text
                    ? GboardHideLongPressAccentsPolicy.normalizeKeptChars(text)
                    : "";
            return new Snapshot(isEnabled, kept);
        } catch (Throwable unavailable) {
            return Snapshot.DISABLED;
        }
    }
}
