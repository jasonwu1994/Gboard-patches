package dev.jason.gboardpatches.extension.typinghistory;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/**
 * All toggles for Typing History. Stored in a private SharedPreferences file
 * owned by the patched Gboard process (same pattern as the repo's other
 * *Settings.java classes, e.g. GboardManualIncognitoSettings).
 *
 * <p>Defaults are deliberately safe: master OFF, password saving OFF,
 * website tracking OFF. Nothing is saved until the user turns the master
 * switch on.
 */
public final class TypingHistoryPreferences {
    private static final String PREFS = "typing_history_prefs";
    private static final String KEY_MASTER = "master_enabled";
    private static final String KEY_SAVE_PASSWORDS = "save_passwords";
    private static final String KEY_WEBSITE_TRACKING = "website_tracking";
    private static final String KEY_AUTO_DELETE_DAYS = "auto_delete_days";
    private static final String KEY_DISABLED_PACKAGES = "disabled_packages";
    private static final String KEY_FAVICON_FETCH = "favicon_fetch";

    /** 0 = never auto-delete. */
    public static final int AUTO_DELETE_NEVER = 0;

    private TypingHistoryPreferences() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean isMasterEnabled(Context context) {
        return prefs(context).getBoolean(KEY_MASTER, false);
    }

    public static void setMasterEnabled(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_MASTER, value).apply();
    }

    /** Separate switch, default OFF. Passwords are never saved unless this is on. */
    public static boolean isSavePasswordsEnabled(Context context) {
        return prefs(context).getBoolean(KEY_SAVE_PASSWORDS, false);
    }

    public static void setSavePasswordsEnabled(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_SAVE_PASSWORDS, value).apply();
    }

    /** Needs the Accessibility permission as well — see TypingHistoryAccessibilityService. */
    public static boolean isWebsiteTrackingEnabled(Context context) {
        return prefs(context).getBoolean(KEY_WEBSITE_TRACKING, false);
    }

    public static void setWebsiteTrackingEnabled(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_WEBSITE_TRACKING, value).apply();
    }

    public static int getAutoDeleteDays(Context context) {
        return prefs(context).getInt(KEY_AUTO_DELETE_DAYS, 90);
    }

    public static void setAutoDeleteDays(Context context, int days) {
        prefs(context).edit().putInt(KEY_AUTO_DELETE_DAYS, days).apply();
    }

    public static Set<String> getDisabledPackages(Context context) {
        return new HashSet<>(prefs(context).getStringSet(KEY_DISABLED_PACKAGES, new HashSet<>()));
    }

    public static void setPackageEnabled(Context context, String packageName, boolean enabled) {
        Set<String> disabled = getDisabledPackages(context);
        if (enabled) disabled.remove(packageName); else disabled.add(packageName);
        prefs(context).edit().putStringSet(KEY_DISABLED_PACKAGES, disabled).apply();
    }

    public static boolean isPackageEnabled(Context context, String packageName) {
        return !getDisabledPackages(context).contains(packageName);
    }

    /** Favicon fetch needs INTERNET. Default OFF — local-only is the default. */
    public static boolean isFaviconFetchEnabled(Context context) {
        return prefs(context).getBoolean(KEY_FAVICON_FETCH, false);
    }

    public static void setFaviconFetchEnabled(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_FAVICON_FETCH, value).apply();
    }
}
