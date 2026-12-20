package dev.jason.gboardpatches.extension.emojifastaccess;

/**
 * Shows Gboard's Emoji Fast Access row in every app instead of only the app categories allowed by
 * the stock {@code fast_access_bar_app_whitelist} flag. A value of {@code "*"} allows every app.
 */
public final class GboardEmojiFastAccessPolicy {
    public static final String FLAG_NAME = "fast_access_bar_app_whitelist";
    public static final String ALL_APPS = "*";

    private GboardEmojiFastAccessPolicy() {}

    public static boolean isTarget(String name, Object value) {
        return FLAG_NAME.equals(name) && value instanceof String;
    }

    public static Object maybeOverride(String name, Object value, Boolean enabled) {
        return isTarget(name, value) && Boolean.TRUE.equals(enabled) ? ALL_APPS : value;
    }
}
