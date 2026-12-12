package dev.jason.gboardpatches.extension.secondtoolbar;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import dev.jason.gboardpatches.extension.secondtoolbar.GboardSecondToolbarConfig.CatalogEntry;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;

/**
 * Settings persistence for Second Toolbar Row, stored inside the shared preferences file
 * so changes sync immediately to Gboard and are included in Global Backup & Restore.
 */
public final class GboardSecondToolbarSettings {
    private GboardSecondToolbarSettings() {
    }

    /**
     * Fast hot-path reader for Gboard's IME process: reads only the toolbar toggle flag without
     * copying the full preference map or parsing catalog/tokens JSON.
     */
    public static boolean readToolbarToggleEnabled(SharedPreferences preferences) {
        if (preferences == null) {
            return GboardSecondToolbarConfig.DEFAULT_TOOLBAR_TOGGLE_ENABLED;
        }
        try {
            return readBooleanDirect(
                    preferences,
                    GboardSecondToolbarConfig.PREF_KEY_TOOLBAR_TOGGLE_ENABLED,
                    GboardSecondToolbarConfig.DEFAULT_TOOLBAR_TOGGLE_ENABLED);
        } catch (Throwable ignored) {
            return GboardSecondToolbarConfig.DEFAULT_TOOLBAR_TOGGLE_ENABLED;
        }
    }

    /**
     * Fast hot-path reader for Gboard's IME process: avoids {@code getAll()} and skips parsing
     * {@code pref_second_toolbar_catalog_json}. Short-circuits token parsing when disabled.
     */
    public static Snapshot readRuntime(SharedPreferences preferences, Boolean enabledOverride) {
        return readRuntime(preferences, enabledOverride, null);
    }

    /**
     * {@code autoCloseOverride} carries a keyboard-side pin change that the stored preferences
     * may not show yet.
     */
    public static Snapshot readRuntime(
            SharedPreferences preferences, Boolean enabledOverride, Boolean autoCloseOverride) {
        if (preferences == null) {
            boolean effectiveEnabled = enabledOverride != null
                    ? enabledOverride.booleanValue()
                    : GboardSecondToolbarConfig.DEFAULT_ENABLED;
            return new Snapshot(
                    effectiveEnabled,
                    GboardSecondToolbarConfig.DEFAULT_TOOLBAR_TOGGLE_ENABLED,
                    GboardSecondToolbarConfig.DEFAULT_POSITION,
                    GboardSecondToolbarConfig.DEFAULT_ALIGNMENT,
                    GboardSecondToolbarConfig.DEFAULT_VISIBLE_COUNT,
                    GboardSecondToolbarConfig.DEFAULT_ICON_SCALE_PERCENT,
                    GboardSecondToolbarConfig.DEFAULT_ROW_HEIGHT_PERCENT,
                    effectiveEnabled ? GboardSecondToolbarConfig.defaultTokens() : Collections.emptyList(),
                    Collections.emptyList());
        }
        try {
            boolean enabled = enabledOverride != null
                    ? enabledOverride.booleanValue()
                    : readBooleanDirect(
                            preferences,
                            GboardSecondToolbarConfig.PREF_KEY_ENABLED,
                            GboardSecondToolbarConfig.DEFAULT_ENABLED);
            boolean toolbarToggleEnabled = readBooleanDirect(
                    preferences,
                    GboardSecondToolbarConfig.PREF_KEY_TOOLBAR_TOGGLE_ENABLED,
                    GboardSecondToolbarConfig.DEFAULT_TOOLBAR_TOGGLE_ENABLED);
            boolean autoCloseAfterTap = autoCloseOverride != null
                    ? autoCloseOverride.booleanValue()
                    : readBooleanDirect(
                            preferences,
                            GboardSecondToolbarConfig.PREF_KEY_AUTO_CLOSE_AFTER_TAP,
                            GboardSecondToolbarConfig.DEFAULT_AUTO_CLOSE_AFTER_TAP);
            if (!enabled) {
                return new Snapshot(
                        false,
                        toolbarToggleEnabled,
                        GboardSecondToolbarConfig.DEFAULT_POSITION,
                        GboardSecondToolbarConfig.DEFAULT_ALIGNMENT,
                        GboardSecondToolbarConfig.DEFAULT_VISIBLE_COUNT,
                        GboardSecondToolbarConfig.DEFAULT_ICON_SCALE_PERCENT,
                        GboardSecondToolbarConfig.DEFAULT_ROW_HEIGHT_PERCENT,
                        Collections.emptyList(),
                        Collections.emptyList());
            }
            String position = GboardSecondToolbarConfig.sanitizePosition(readStringDirect(
                    preferences,
                    GboardSecondToolbarConfig.PREF_KEY_POSITION,
                    GboardSecondToolbarConfig.DEFAULT_POSITION));
            String alignment = GboardSecondToolbarConfig.sanitizeAlignment(readStringDirect(
                    preferences,
                    GboardSecondToolbarConfig.PREF_KEY_ALIGNMENT,
                    GboardSecondToolbarConfig.DEFAULT_ALIGNMENT));
            int visibleCount = GboardSecondToolbarConfig.sanitizeVisibleCount(readIntDirect(
                    preferences,
                    GboardSecondToolbarConfig.PREF_KEY_VISIBLE_COUNT,
                    GboardSecondToolbarConfig.DEFAULT_VISIBLE_COUNT));
            int iconScalePercent = GboardSecondToolbarConfig.sanitizeIconScalePercent(readIntDirect(
                    preferences,
                    GboardSecondToolbarConfig.PREF_KEY_ICON_SCALE_PERCENT,
                    GboardSecondToolbarConfig.DEFAULT_ICON_SCALE_PERCENT));
            int rowHeightPercent = GboardSecondToolbarConfig.sanitizeRowHeightPercent(readIntDirect(
                    preferences,
                    GboardSecondToolbarConfig.PREF_KEY_ROW_HEIGHT_PERCENT,
                    GboardSecondToolbarConfig.DEFAULT_ROW_HEIGHT_PERCENT));
            String tokensRaw = readStringDirect(
                    preferences,
                    GboardSecondToolbarConfig.PREF_KEY_TOKENS_JSON,
                    "");
            return new Snapshot(
                    true,
                    toolbarToggleEnabled,
                    position,
                    alignment,
                    visibleCount,
                    iconScalePercent,
                    rowHeightPercent,
                    GboardSecondToolbarConfig.parseTokensJson(tokensRaw),
                    Collections.emptyList(),
                    autoCloseAfterTap);
        } catch (Throwable ignored) {
            return new Snapshot(
                    GboardSecondToolbarConfig.DEFAULT_ENABLED,
                    GboardSecondToolbarConfig.DEFAULT_TOOLBAR_TOGGLE_ENABLED,
                    GboardSecondToolbarConfig.DEFAULT_POSITION,
                    GboardSecondToolbarConfig.DEFAULT_ALIGNMENT,
                    GboardSecondToolbarConfig.DEFAULT_VISIBLE_COUNT,
                    GboardSecondToolbarConfig.DEFAULT_ICON_SCALE_PERCENT,
                    GboardSecondToolbarConfig.DEFAULT_ROW_HEIGHT_PERCENT,
                    Collections.emptyList(),
                    Collections.emptyList());
        }
    }

    public static Snapshot read(SharedPreferences preferences) {
        if (preferences == null) {
            return new Snapshot(
                    GboardSecondToolbarConfig.DEFAULT_ENABLED,
                    GboardSecondToolbarConfig.DEFAULT_TOOLBAR_TOGGLE_ENABLED,
                    GboardSecondToolbarConfig.DEFAULT_POSITION,
                    GboardSecondToolbarConfig.DEFAULT_ALIGNMENT,
                    GboardSecondToolbarConfig.DEFAULT_VISIBLE_COUNT,
                    GboardSecondToolbarConfig.DEFAULT_ICON_SCALE_PERCENT,
                    GboardSecondToolbarConfig.DEFAULT_ROW_HEIGHT_PERCENT,
                    GboardSecondToolbarConfig.defaultTokens(),
                    Collections.emptyList());
        }
        try {
            Map<String, ?> values = preferences.getAll();
            boolean enabled = readBoolean(
                    values,
                    preferences,
                    GboardSecondToolbarConfig.PREF_KEY_ENABLED,
                    GboardSecondToolbarConfig.DEFAULT_ENABLED);
            boolean toolbarToggleEnabled = readBoolean(
                    values,
                    preferences,
                    GboardSecondToolbarConfig.PREF_KEY_TOOLBAR_TOGGLE_ENABLED,
                    GboardSecondToolbarConfig.DEFAULT_TOOLBAR_TOGGLE_ENABLED);
            String position = GboardSecondToolbarConfig.sanitizePosition(readString(
                    values,
                    preferences,
                    GboardSecondToolbarConfig.PREF_KEY_POSITION,
                    GboardSecondToolbarConfig.DEFAULT_POSITION));
            String alignment = GboardSecondToolbarConfig.sanitizeAlignment(readString(
                    values,
                    preferences,
                    GboardSecondToolbarConfig.PREF_KEY_ALIGNMENT,
                    GboardSecondToolbarConfig.DEFAULT_ALIGNMENT));
            int visibleCount = GboardSecondToolbarConfig.sanitizeVisibleCount(readInt(
                    values,
                    preferences,
                    GboardSecondToolbarConfig.PREF_KEY_VISIBLE_COUNT,
                    GboardSecondToolbarConfig.DEFAULT_VISIBLE_COUNT));
            int iconScalePercent = GboardSecondToolbarConfig.sanitizeIconScalePercent(readInt(
                    values,
                    preferences,
                    GboardSecondToolbarConfig.PREF_KEY_ICON_SCALE_PERCENT,
                    GboardSecondToolbarConfig.DEFAULT_ICON_SCALE_PERCENT));
            int rowHeightPercent = GboardSecondToolbarConfig.sanitizeRowHeightPercent(readInt(
                    values,
                    preferences,
                    GboardSecondToolbarConfig.PREF_KEY_ROW_HEIGHT_PERCENT,
                    GboardSecondToolbarConfig.DEFAULT_ROW_HEIGHT_PERCENT));
            String tokensRaw = readString(
                    values,
                    preferences,
                    GboardSecondToolbarConfig.PREF_KEY_TOKENS_JSON,
                    "");
            String catalogRaw = readString(
                    values,
                    preferences,
                    GboardSecondToolbarConfig.PREF_KEY_CATALOG_JSON,
                    "");
            boolean autoCloseAfterTap = readBoolean(
                    values,
                    preferences,
                    GboardSecondToolbarConfig.PREF_KEY_AUTO_CLOSE_AFTER_TAP,
                    GboardSecondToolbarConfig.DEFAULT_AUTO_CLOSE_AFTER_TAP);
            return new Snapshot(
                    enabled,
                    toolbarToggleEnabled,
                    position,
                    alignment,
                    visibleCount,
                    iconScalePercent,
                    rowHeightPercent,
                    GboardSecondToolbarConfig.parseTokensJson(tokensRaw),
                    GboardSecondToolbarConfig.parseCatalogJson(catalogRaw),
                    autoCloseAfterTap);
        } catch (Throwable ignored) {
            return new Snapshot(
                    GboardSecondToolbarConfig.DEFAULT_ENABLED,
                    GboardSecondToolbarConfig.DEFAULT_TOOLBAR_TOGGLE_ENABLED,
                    GboardSecondToolbarConfig.DEFAULT_POSITION,
                    GboardSecondToolbarConfig.DEFAULT_ALIGNMENT,
                    GboardSecondToolbarConfig.DEFAULT_VISIBLE_COUNT,
                    GboardSecondToolbarConfig.DEFAULT_ICON_SCALE_PERCENT,
                    GboardSecondToolbarConfig.DEFAULT_ROW_HEIGHT_PERCENT,
                    GboardSecondToolbarConfig.defaultTokens(),
                    Collections.emptyList());
        }
    }

    public static void ensureDefaults(SharedPreferences preferences) {
        if (preferences == null) {
            return;
        }
        try {
            SharedPreferences.Editor editor = null;
            if (!preferences.contains(GboardSecondToolbarConfig.PREF_KEY_ENABLED)) {
                editor = preferences.edit().putBoolean(
                        GboardSecondToolbarConfig.PREF_KEY_ENABLED,
                        GboardSecondToolbarConfig.DEFAULT_ENABLED);
            }
            if (!preferences.contains(GboardSecondToolbarConfig.PREF_KEY_TOOLBAR_TOGGLE_ENABLED)) {
                editor = editor == null ? preferences.edit() : editor;
                editor.putBoolean(
                        GboardSecondToolbarConfig.PREF_KEY_TOOLBAR_TOGGLE_ENABLED,
                        GboardSecondToolbarConfig.DEFAULT_TOOLBAR_TOGGLE_ENABLED);
            }
            if (!preferences.contains(GboardSecondToolbarConfig.PREF_KEY_AUTO_CLOSE_AFTER_TAP)) {
                editor = editor == null ? preferences.edit() : editor;
                editor.putBoolean(
                        GboardSecondToolbarConfig.PREF_KEY_AUTO_CLOSE_AFTER_TAP,
                        GboardSecondToolbarConfig.DEFAULT_AUTO_CLOSE_AFTER_TAP);
            }
            if (!preferences.contains(GboardSecondToolbarConfig.PREF_KEY_POSITION)) {
                editor = editor == null ? preferences.edit() : editor;
                editor.putString(
                        GboardSecondToolbarConfig.PREF_KEY_POSITION,
                        GboardSecondToolbarConfig.DEFAULT_POSITION);
            }
            if (!preferences.contains(GboardSecondToolbarConfig.PREF_KEY_ALIGNMENT)) {
                editor = editor == null ? preferences.edit() : editor;
                editor.putString(
                        GboardSecondToolbarConfig.PREF_KEY_ALIGNMENT,
                        GboardSecondToolbarConfig.DEFAULT_ALIGNMENT);
            }
            if (!preferences.contains(GboardSecondToolbarConfig.PREF_KEY_VISIBLE_COUNT)) {
                editor = editor == null ? preferences.edit() : editor;
                editor.putInt(
                        GboardSecondToolbarConfig.PREF_KEY_VISIBLE_COUNT,
                        GboardSecondToolbarConfig.DEFAULT_VISIBLE_COUNT);
            }
            if (!preferences.contains(GboardSecondToolbarConfig.PREF_KEY_ICON_SCALE_PERCENT)) {
                editor = editor == null ? preferences.edit() : editor;
                editor.putInt(
                        GboardSecondToolbarConfig.PREF_KEY_ICON_SCALE_PERCENT,
                        GboardSecondToolbarConfig.DEFAULT_ICON_SCALE_PERCENT);
            }
            if (!preferences.contains(GboardSecondToolbarConfig.PREF_KEY_ROW_HEIGHT_PERCENT)) {
                editor = editor == null ? preferences.edit() : editor;
                editor.putInt(
                        GboardSecondToolbarConfig.PREF_KEY_ROW_HEIGHT_PERCENT,
                        GboardSecondToolbarConfig.DEFAULT_ROW_HEIGHT_PERCENT);
            }
            if (!preferences.contains(GboardSecondToolbarConfig.PREF_KEY_TOKENS_JSON)) {
                editor = editor == null ? preferences.edit() : editor;
                editor.putString(
                        GboardSecondToolbarConfig.PREF_KEY_TOKENS_JSON,
                        GboardSecondToolbarConfig.serializeTokensJson(
                                GboardSecondToolbarConfig.defaultTokens()));
            }
            if (editor != null) {
                editor.apply();
            }
        } catch (Throwable ignored) {
        }
    }

    public static boolean writeEnabled(Context context, boolean enabled) {
        if (context == null) {
            return false;
        }
        try {
            SharedPreferences preferences = GboardPatchesSettings.preferencesOrNull(context);
            if (preferences == null) {
                return false;
            }
            boolean committed = preferences
                    .edit()
                    .putBoolean(GboardSecondToolbarConfig.PREF_KEY_ENABLED, enabled)
                    .commit();
            return committed;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Keyboard-side toggle write. Runs on the IME main thread, so it uses apply(): the new value
     * is visible to the next read at once and the disk write happens in the background.
     */
    public static boolean applyEnabledFromKeyboard(Context context, boolean enabled) {
        if (context == null) {
            return false;
        }
        try {
            SharedPreferences preferences = GboardPatchesSettings.preferencesOrNull(context);
            if (preferences == null) {
                return false;
            }
            preferences.edit()
                    .putBoolean(GboardSecondToolbarConfig.PREF_KEY_ENABLED, enabled)
                    .apply();
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean writeToolbarToggleEnabled(Context context, boolean enabled) {
        if (context == null) {
            return false;
        }
        try {
            SharedPreferences preferences = GboardPatchesSettings.preferencesOrNull(context);
            if (preferences == null) {
                return false;
            }
            boolean committed = preferences
                    .edit()
                    .putBoolean(GboardSecondToolbarConfig.PREF_KEY_TOOLBAR_TOGGLE_ENABLED, enabled)
                    .commit();
            return committed;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean writeAutoCloseAfterTap(Context context, boolean autoClose) {
        if (context == null) {
            return false;
        }
        try {
            SharedPreferences preferences = GboardPatchesSettings.preferencesOrNull(context);
            if (preferences == null) {
                return false;
            }
            return preferences
                    .edit()
                    .putBoolean(GboardSecondToolbarConfig.PREF_KEY_AUTO_CLOSE_AFTER_TAP, autoClose)
                    .commit();
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Keyboard-side pin write. Runs on the IME main thread, so it uses apply(): the new value
     * is visible to the next read at once and the disk write happens in the background.
     */
    public static boolean applyAutoCloseFromKeyboard(Context context, boolean autoClose) {
        if (context == null) {
            return false;
        }
        try {
            SharedPreferences preferences = GboardPatchesSettings.preferencesOrNull(context);
            if (preferences == null) {
                return false;
            }
            preferences.edit()
                    .putBoolean(GboardSecondToolbarConfig.PREF_KEY_AUTO_CLOSE_AFTER_TAP, autoClose)
                    .apply();
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean writePosition(Context context, String position) {
        if (context == null) {
            return false;
        }
        try {
            String safe = GboardSecondToolbarConfig.sanitizePosition(position);
            SharedPreferences preferences = GboardPatchesSettings.preferencesOrNull(context);
            if (preferences == null) {
                return false;
            }
            boolean committed = preferences
                    .edit()
                    .putString(GboardSecondToolbarConfig.PREF_KEY_POSITION, safe)
                    .commit();
            return committed;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean writeAlignment(Context context, String alignment) {
        if (context == null) {
            return false;
        }
        try {
            String safe = GboardSecondToolbarConfig.sanitizeAlignment(alignment);
            SharedPreferences preferences = GboardPatchesSettings.preferencesOrNull(context);
            if (preferences == null) {
                return false;
            }
            return preferences
                    .edit()
                    .putString(GboardSecondToolbarConfig.PREF_KEY_ALIGNMENT, safe)
                    .commit();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean writeVisibleCount(Context context, int visibleCount) {
        if (context == null) {
            return false;
        }
        try {
            int safe = GboardSecondToolbarConfig.sanitizeVisibleCount(visibleCount);
            SharedPreferences preferences = GboardPatchesSettings.preferencesOrNull(context);
            if (preferences == null) {
                return false;
            }
            return preferences
                    .edit()
                    .putInt(GboardSecondToolbarConfig.PREF_KEY_VISIBLE_COUNT, safe)
                    .commit();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean writeIconScalePercent(Context context, int percent) {
        if (context == null) {
            return false;
        }
        try {
            int safe = GboardSecondToolbarConfig.sanitizeIconScalePercent(percent);
            SharedPreferences preferences = GboardPatchesSettings.preferencesOrNull(context);
            if (preferences == null) {
                return false;
            }
            return preferences
                    .edit()
                    .putInt(GboardSecondToolbarConfig.PREF_KEY_ICON_SCALE_PERCENT, safe)
                    .commit();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean writeRowHeightPercent(Context context, int percent) {
        if (context == null) {
            return false;
        }
        try {
            int safe = GboardSecondToolbarConfig.sanitizeRowHeightPercent(percent);
            SharedPreferences preferences = GboardPatchesSettings.preferencesOrNull(context);
            if (preferences == null) {
                return false;
            }
            return preferences
                    .edit()
                    .putInt(GboardSecondToolbarConfig.PREF_KEY_ROW_HEIGHT_PERCENT, safe)
                    .commit();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean writeSelectedTokens(Context context, List<String> tokens) {
        if (context == null) {
            return false;
        }
        try {
            String serialized = GboardSecondToolbarConfig.serializeTokensJson(tokens);
            SharedPreferences preferences = GboardPatchesSettings.preferencesOrNull(context);
            if (preferences == null) {
                return false;
            }
            boolean committed = preferences
                    .edit()
                    .putString(GboardSecondToolbarConfig.PREF_KEY_TOKENS_JSON, serialized)
                    .commit();
            return committed;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean writeDiscoveredCatalogJson(Context context, String catalogJson) {
        if (context == null) {
            return false;
        }
        try {
            SharedPreferences prefs = GboardPatchesSettings.preferencesOrNull(context);
            if (prefs == null) {
                return false;
            }
            List<CatalogEntry> sanitized = GboardSecondToolbarConfig.parseCatalogJson(catalogJson);
            if (sanitized.isEmpty()) {
                return false;
            }
            String canonical = GboardSecondToolbarConfig.serializeCatalogJson(sanitized);
            if (canonical.equals(readStringDirect(
                    prefs, GboardSecondToolbarConfig.PREF_KEY_CATALOG_JSON, ""))) {
                return true;
            }
            // Runs on the IME main thread: apply() updates memory now and writes in the background.
            prefs.edit()
                    .putString(GboardSecondToolbarConfig.PREF_KEY_CATALOG_JSON, canonical)
                    .apply();
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean readBooleanDirect(
            SharedPreferences preferences,
            String key,
            boolean defaultValue) {
        if (preferences == null || !preferences.contains(key)) {
            return defaultValue;
        }
        try {
            return preferences.getBoolean(key, defaultValue);
        } catch (ClassCastException ignored) {
            try {
                String value = preferences.getString(key, null);
                if ("true".equalsIgnoreCase(value)) {
                    return true;
                }
                if ("false".equalsIgnoreCase(value)) {
                    return false;
                }
            } catch (Throwable ignoredAgain) {
            }
            return defaultValue;
        }
    }

    private static String readStringDirect(
            SharedPreferences preferences,
            String key,
            String defaultValue) {
        if (preferences == null || !preferences.contains(key)) {
            return defaultValue;
        }
        try {
            String value = preferences.getString(key, defaultValue);
            return value != null ? value : defaultValue;
        } catch (ClassCastException ignored) {
            return defaultValue;
        }
    }

    private static int readIntDirect(
            SharedPreferences preferences,
            String key,
            int defaultValue) {
        if (preferences == null || !preferences.contains(key)) {
            return defaultValue;
        }
        try {
            return preferences.getInt(key, defaultValue);
        } catch (ClassCastException ignored) {
            try {
                String value = preferences.getString(key, null);
                if (value != null) {
                    return Integer.parseInt(value.trim());
                }
            } catch (Throwable ignoredAgain) {
            }
            return defaultValue;
        }
    }

    private static boolean readBoolean(
            Map<String, ?> values,
            SharedPreferences preferences,
            String key,
            boolean defaultValue) {
        Object raw = values == null ? null : values.get(key);
        if (raw == null && !preferences.contains(key)) {
            return defaultValue;
        }
        if (raw instanceof Boolean value) {
            return value.booleanValue();
        }
        if (raw instanceof String value) {
            if ("true".equalsIgnoreCase(value)) {
                return true;
            }
            if ("false".equalsIgnoreCase(value)) {
                return false;
            }
        }
        return defaultValue;
    }

    private static String readString(
            Map<String, ?> values,
            SharedPreferences preferences,
            String key,
            String defaultValue) {
        Object raw = values == null ? null : values.get(key);
        if (raw == null && !preferences.contains(key)) {
            return defaultValue;
        }
        return raw instanceof String value ? value : defaultValue;
    }

    private static int readInt(
            Map<String, ?> values,
            SharedPreferences preferences,
            String key,
            int defaultValue) {
        Object raw = values == null ? null : values.get(key);
        if (raw == null && !preferences.contains(key)) {
            return defaultValue;
        }
        if (raw instanceof Number number) {
            return number.intValue();
        }
        if (raw instanceof String value) {
            try {
                return Integer.parseInt(value.trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return defaultValue;
    }

    public static final class Snapshot {
        public final boolean enabled;
        public final boolean toolbarToggleEnabled;
        public final String position;
        public final boolean positionAbove;
        public final String alignment;
        public final int visibleCount;
        public final int iconScalePercent;
        public final int rowHeightPercent;
        public final List<String> selectedTokens;
        public final List<CatalogEntry> catalog;
        public final boolean autoCloseAfterTap;

        public Snapshot(
                boolean enabled,
                boolean toolbarToggleEnabled,
                String position,
                List<String> selectedTokens,
                List<CatalogEntry> catalog) {
            this(
                    enabled,
                    toolbarToggleEnabled,
                    position,
                    GboardSecondToolbarConfig.DEFAULT_ALIGNMENT,
                    GboardSecondToolbarConfig.DEFAULT_VISIBLE_COUNT,
                    GboardSecondToolbarConfig.DEFAULT_ICON_SCALE_PERCENT,
                    GboardSecondToolbarConfig.DEFAULT_ROW_HEIGHT_PERCENT,
                    selectedTokens,
                    catalog);
        }

        public Snapshot(
                boolean enabled,
                boolean toolbarToggleEnabled,
                String position,
                String alignment,
                int iconScalePercent,
                int rowHeightPercent,
                List<String> selectedTokens,
                List<CatalogEntry> catalog) {
            this(
                    enabled,
                    toolbarToggleEnabled,
                    position,
                    alignment,
                    GboardSecondToolbarConfig.DEFAULT_VISIBLE_COUNT,
                    iconScalePercent,
                    rowHeightPercent,
                    selectedTokens,
                    catalog);
        }

        public Snapshot(
                boolean enabled,
                boolean toolbarToggleEnabled,
                String position,
                String alignment,
                int visibleCount,
                int iconScalePercent,
                int rowHeightPercent,
                List<String> selectedTokens,
                List<CatalogEntry> catalog) {
            this(
                    enabled,
                    toolbarToggleEnabled,
                    position,
                    alignment,
                    visibleCount,
                    iconScalePercent,
                    rowHeightPercent,
                    selectedTokens,
                    catalog,
                    GboardSecondToolbarConfig.DEFAULT_AUTO_CLOSE_AFTER_TAP);
        }

        public Snapshot(
                boolean enabled,
                boolean toolbarToggleEnabled,
                String position,
                String alignment,
                int visibleCount,
                int iconScalePercent,
                int rowHeightPercent,
                List<String> selectedTokens,
                List<CatalogEntry> catalog,
                boolean autoCloseAfterTap) {
            this.enabled = enabled;
            this.autoCloseAfterTap = autoCloseAfterTap;
            this.toolbarToggleEnabled = toolbarToggleEnabled;
            this.position = GboardSecondToolbarConfig.sanitizePosition(position);
            this.positionAbove = GboardSecondToolbarConfig.isPositionAbove(this.position);
            this.alignment = GboardSecondToolbarConfig.sanitizeAlignment(alignment);
            this.visibleCount = GboardSecondToolbarConfig.sanitizeVisibleCount(visibleCount);
            this.iconScalePercent =
                    GboardSecondToolbarConfig.sanitizeIconScalePercent(iconScalePercent);
            this.rowHeightPercent =
                    GboardSecondToolbarConfig.sanitizeRowHeightPercent(rowHeightPercent);
            this.selectedTokens = selectedTokens != null
                    ? Collections.unmodifiableList(selectedTokens)
                    : Collections.emptyList();
            this.catalog = catalog != null
                    ? Collections.unmodifiableList(catalog)
                    : Collections.emptyList();
        }
    }
}
