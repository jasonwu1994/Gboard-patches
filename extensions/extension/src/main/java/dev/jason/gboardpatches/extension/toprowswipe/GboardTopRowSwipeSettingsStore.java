package dev.jason.gboardpatches.extension.toprowswipe;

import static dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSettings.PREF_FILE;
import static dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSettings.PREF_KEY_GLOBAL_SCRIPTS;
import static dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_GLOBAL_JAVA_SCRIPT;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;
import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSettings.ActionGroup;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSettings.JavaScriptRuntimeLimits;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSettings.RuntimeSettings;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSettings.SlotText;

final class GboardTopRowSwipeSettingsStore {
    private GboardTopRowSwipeSettingsStore() {
    }

    /**
     * Credential-protected storage is unreadable before the first unlock (Direct Boot); report
     * it as unavailable so callers keep stock behaviour instead of touching the locked file.
     */
    static SharedPreferences preferences(Context context) {
        Context lookupContext = resolveLookupContext(context);
        if (lookupContext == null || !GboardPatchesSettings.isUserUnlocked(lookupContext)) {
            return null;
        }
        return lookupContext.getSharedPreferences(
                GboardTopRowSwipeSettings.PREF_FILE,
                Context.MODE_PRIVATE);
    }

    static void ensureDefaults(Context context) {
        SharedPreferences preferences = preferences(context);
        boolean modified = ensureDefaultsReturningModified(preferences, context);
        if (modified) {
            scheduleLocalMirrorSync(context);
        } else {
            initializeRemoteSync(resolveLookupContext(context));
        }
    }

    static void ensureDefaults(SharedPreferences preferences) {
        ensureDefaultsReturningModified(preferences, null);
    }

    private static boolean ensureDefaultsReturningModified(SharedPreferences preferences, Context context) {
        if (preferences == null) {
            return false;
        }
        boolean migrated = migrateLegacyKeys(preferences);
        SharedPreferences.Editor editor = null;
        if (!preferences.contains(GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_ENABLED)) {
            editor = preferences.edit();
            editor.putBoolean(
                    GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_ENABLED,
                    GboardTopRowSwipeSettings.DEFAULT_ENABLED);
        }
        if (!preferences.contains(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_TOOLBAR_PANEL_ENABLED)) {
            editor = ensureEditor(editor, preferences);
            editor.putBoolean(
                    GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_TOOLBAR_PANEL_ENABLED,
                    GboardTopRowSwipeSettings.DEFAULT_TOOLBAR_PANEL_ENABLED);
        }
        if (!preferences.contains(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_PANEL_AUTO_CLOSE)) {
            editor = ensureEditor(editor, preferences);
            editor.putBoolean(
                    GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_PANEL_AUTO_CLOSE,
                    GboardTopRowSwipeSettings.DEFAULT_PANEL_AUTO_CLOSE);
        }
        if (!preferences.contains(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_PANEL_COLUMNS)) {
            editor = ensureEditor(editor, preferences);
            editor.putInt(
                    GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_PANEL_COLUMNS,
                    GboardTopRowSwipeSettings.DEFAULT_PANEL_COLUMNS);
        }
        if (!preferences.contains(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_GROUPS_JSON)) {
            editor = ensureEditor(editor, preferences);
            editor.putString(
                    GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_GROUPS_JSON,
                    GboardTopRowSwipeSettingsPreviewData.serializeGroupsJson(
                            GboardTopRowSwipeSettingsPreviewData.defaultGroups()));
        }
        if (!preferences.contains(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_ACTIONS_JSON)) {
            editor = ensureEditor(editor, preferences);
            List<ActionGroup> groups = readGroups(preferences);
            int timeoutMaxMs = readJavaScriptRuntimeLimits(preferences).timeoutMaxMs;
            editor.putString(
                    GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_ACTIONS_JSON,
                    GboardTopRowSwipeSettingsPreviewData.serializeActionsJson(
                            GboardTopRowSwipeSettingsPreviewData.defaultSlots(),
                            groups,
                            timeoutMaxMs));
        }
        if (!preferences.contains(PREF_KEY_GLOBAL_SCRIPTS)) {
            Object legacy = preferences.getAll().get(PREF_KEY_TOP_ROW_SWIPE_GLOBAL_JAVA_SCRIPT);
            if (legacy instanceof String code) {
                editor = ensureEditor(editor, preferences);
                putGlobals(editor, QuickJsGlobals.legacy(code, defaultScriptName(context)));
            } else if (legacy == null) {
                editor = ensureEditor(editor, preferences);
                editor.putString(PREF_KEY_GLOBAL_SCRIPTS, "[]");
            }
        }
        if (!preferences.contains(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_RESPONSE_BODY_LIMIT_BYTES)) {
            editor = ensureEditor(editor, preferences);
            editor.putInt(
                    GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_RESPONSE_BODY_LIMIT_BYTES,
                    GboardTopRowSwipeSettings.DEFAULT_RESPONSE_BODY_LIMIT_BYTES);
        }
        if (!preferences.contains(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_TIMEOUT_MAX_MS)) {
            editor = ensureEditor(editor, preferences);
            editor.putInt(
                    GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_TIMEOUT_MAX_MS,
                    GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MAX_MS);
        }
        if (!preferences.contains(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_MEMORY_LIMIT_BYTES)) {
            editor = ensureEditor(editor, preferences);
            editor.putInt(
                    GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_MEMORY_LIMIT_BYTES,
                    GboardTopRowSwipeSettings.DEFAULT_MEMORY_LIMIT_BYTES);
        }
        if (!preferences.contains(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_MAX_STACK_BYTES)) {
            editor = ensureEditor(editor, preferences);
            editor.putInt(
                    GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_MAX_STACK_BYTES,
                    GboardTopRowSwipeSettings.DEFAULT_MAX_STACK_BYTES);
        }
        if (!preferences.contains(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_STORAGE_LIMIT_BYTES)) {
            editor = ensureEditor(editor, preferences);
            editor.putInt(
                    GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_STORAGE_LIMIT_BYTES,
                    GboardTopRowSwipeSettings.DEFAULT_STORAGE_LIMIT_BYTES);
        }
        if (!preferences.contains(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_STORAGE_JSON)) {
            editor = ensureEditor(editor, preferences);
            editor.putString(
                    GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_STORAGE_JSON,
                    "{}");
        }
        if (editor != null) {
            editor.apply();
            return true;
        }
        return migrated;
    }

    static boolean migrateLegacyKeys(SharedPreferences preferences) {
        if (preferences == null) {
            return false;
        }
        Map<String, ?> all = preferences.getAll();
        if (all == null || all.isEmpty()) {
            return false;
        }
        boolean hasLegacy = false;
        for (String key : all.keySet()) {
            if (key != null && (key.startsWith(GboardTopRowSwipeSettings.LEGACY_PREF_PREFIX)
                    || GboardTopRowSwipeSettings.isObsoleteSwipePreferenceKey(key))) {
                hasLegacy = true;
                break;
            }
        }
        if (!hasLegacy) {
            return false;
        }
        SharedPreferences.Editor editor = preferences.edit();
        for (Map.Entry<String, ?> entry : all.entrySet()) {
            String key = entry.getKey();
            if (key == null) {
                continue;
            }
            if (key.startsWith(GboardTopRowSwipeSettings.LEGACY_PREF_PREFIX)
                    || GboardTopRowSwipeSettings.isObsoleteSwipePreferenceKey(key)) {
                String canonical = GboardTopRowSwipeSettings.canonicalPreferenceKey(key);
                if (canonical != null && !all.containsKey(canonical)) {
                    putAnyValue(editor, canonical, entry.getValue());
                }
                editor.remove(key);
            }
        }
        Object rawActions = all.containsKey(
                GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_ACTIONS_JSON)
                ? all.get(GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_ACTIONS_JSON)
                : all.get("pref_top_row_swipe_actions_json");
        boolean hasValidActions = rawActions instanceof String actionsStr
                && hasNonEmptyActionsJson(actionsStr);
        if (!hasValidActions) {
            String reconstructed = reconstructActionsJsonFromLegacySlots(all);
            if (reconstructed != null) {
                editor.putString(
                        GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_ACTIONS_JSON,
                        reconstructed);
            }
        }
        editor.apply();
        return true;
    }

    static boolean hasNonEmptyActionsJson(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return false;
        }
        List<SlotText> parsed = GboardTopRowSwipeSettingsPreviewData.parseActionsJson(
                raw,
                GboardTopRowSwipeSettingsPreviewData.defaultGroups(),
                GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MAX_MS);
        return parsed != null && !parsed.isEmpty();
    }

    static void removeLegacyKeys(SharedPreferences preferences, SharedPreferences.Editor editor) {
        if (preferences == null || editor == null) {
            return;
        }
        Map<String, ?> all = preferences.getAll();
        if (all == null || all.isEmpty()) {
            return;
        }
        for (String key : all.keySet()) {
            if (key != null && (key.startsWith(GboardTopRowSwipeSettings.LEGACY_PREF_PREFIX)
                    || GboardTopRowSwipeSettings.isObsoleteSwipePreferenceKey(key))) {
                editor.remove(key);
            }
        }
    }

    static String reconstructActionsJsonFromLegacySlots(Map<String, ?> values) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        boolean hasAnySlotKey = false;
        for (String key : values.keySet()) {
            if (GboardTopRowSwipeSettings.isLegacySlotPreferenceKey(key)) {
                hasAnySlotKey = true;
                break;
            }
        }
        if (!hasAnySlotKey) {
            return null;
        }
        JavaScriptRuntimeLimits limits = javaScriptRuntimeLimitsFromValues(values);
        Object rawGroups = lookupValue(
                values, GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_GROUPS_JSON);
        List<ActionGroup> groups = GboardTopRowSwipeSettingsPreviewData.parseGroupsJson(
                rawGroups instanceof String s ? s : null);
        List<SlotText> slots = readLegacySlotsFromMap(values, limits.timeoutMaxMs);
        List<SlotText> actions = GboardTopRowSwipeSettingsPreviewData.sanitizeDynamicActions(
                slots, groups, limits.timeoutMaxMs);
        return GboardTopRowSwipeSettingsPreviewData.serializeActionsJson(
                actions, groups, limits.timeoutMaxMs);
    }

    private static void putAnyValue(SharedPreferences.Editor editor, String key, Object value) {
        if (value instanceof Boolean b) {
            editor.putBoolean(key, b.booleanValue());
        } else if (value instanceof Integer i) {
            editor.putInt(key, i.intValue());
        } else if (value instanceof Long l) {
            editor.putLong(key, l.longValue());
        } else if (value instanceof Float f) {
            editor.putFloat(key, f.floatValue());
        } else if (value instanceof String s) {
            editor.putString(key, s);
        } else if (value instanceof Set<?> set) {
            Set<String> copy = new HashSet<String>();
            for (Object item : set) {
                if (item instanceof String s) {
                    copy.add(s);
                }
            }
            editor.putStringSet(key, copy);
        }
    }

    static boolean readEnabled(Context context) {
        SharedPreferences preferences = preferences(context);
        ensureDefaults(preferences);
        return readEnabled(preferences);
    }

    static boolean readEnabled(SharedPreferences preferences) {
        if (preferences == null) {
            return GboardTopRowSwipeSettings.DEFAULT_ENABLED;
        }
        Object value = lookupValue(
                preferences.getAll(),
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_ENABLED);
        if (value instanceof Boolean booleanValue) {
            return booleanValue;
        }
        if (value instanceof String stringValue) {
            return Boolean.parseBoolean(stringValue);
        }
        return GboardTopRowSwipeSettings.DEFAULT_ENABLED;
    }

    static boolean readZhuyinEnabled(Context context) {
        SharedPreferences preferences = preferences(context);
        ensureDefaults(preferences);
        return readZhuyinEnabled(preferences);
    }

    static boolean readSwipeGestureEnabled(Context context) {
        SharedPreferences preferences = preferences(context);
        ensureDefaults(preferences);
        return readSwipeGestureEnabled(preferences);
    }

    static boolean readSwipeGestureEnabled(SharedPreferences preferences) {
        return readBoolean(
                preferences,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_GESTURE_ENABLED,
                GboardTopRowSwipeSettings.DEFAULT_SWIPE_GESTURE_ENABLED);
    }

    static boolean readToolbarPanelEnabled(Context context) {
        SharedPreferences preferences = preferences(context);
        ensureDefaults(preferences);
        return readToolbarPanelEnabled(preferences);
    }

    static boolean readToolbarPanelEnabled(SharedPreferences preferences) {
        return readBoolean(
                preferences,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_TOOLBAR_PANEL_ENABLED,
                GboardTopRowSwipeSettings.DEFAULT_TOOLBAR_PANEL_ENABLED);
    }

    static boolean readDebugErrors(Context context) {
        return readBoolean(preferences(context),
                GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_DEBUG_ERRORS, false);
    }

    static void writeDebugErrors(Context context, boolean enabled) {
        writeBoolean(preferences(context),
                GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_DEBUG_ERRORS, enabled);
        scheduleLocalMirrorSync(context);
    }

    static boolean readPanelAutoClose(Context context) {
        SharedPreferences preferences = preferences(context);
        ensureDefaults(preferences);
        return readPanelAutoClose(preferences);
    }

    static boolean readPanelAutoClose(SharedPreferences preferences) {
        return readBoolean(
                preferences,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_PANEL_AUTO_CLOSE,
                GboardTopRowSwipeSettings.DEFAULT_PANEL_AUTO_CLOSE);
    }

    static int readPanelColumns(Context context) {
        SharedPreferences preferences = preferences(context);
        ensureDefaults(preferences);
        return readPanelColumns(preferences);
    }

    static int readPanelColumns(SharedPreferences preferences) {
        if (preferences == null) {
            return GboardTopRowSwipeSettings.DEFAULT_PANEL_COLUMNS;
        }
        Integer raw = integerValue(lookupValue(
                preferences.getAll(),
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_PANEL_COLUMNS));
        return GboardTopRowSwipeSettingsPreviewData.sanitizePanelColumns(
                raw != null ? raw.intValue() : GboardTopRowSwipeSettings.DEFAULT_PANEL_COLUMNS);
    }

    static List<ActionGroup> readGroups(Context context) {
        SharedPreferences preferences = preferences(context);
        ensureDefaults(preferences);
        return readGroups(preferences);
    }

    static List<ActionGroup> readGroups(SharedPreferences preferences) {
        if (preferences == null) {
            return GboardTopRowSwipeSettingsPreviewData.defaultGroups();
        }
        String json = readString(
                preferences,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_GROUPS_JSON,
                null);
        return GboardTopRowSwipeSettingsPreviewData.parseGroupsJson(json);
    }

    static List<SlotText> readActions(Context context) {
        SharedPreferences preferences = preferences(context);
        ensureDefaults(preferences);
        return readActions(preferences);
    }

    static List<SlotText> readActions(SharedPreferences preferences) {
        if (preferences == null) {
            return GboardTopRowSwipeSettingsPreviewData.defaultSlots();
        }
        JavaScriptRuntimeLimits limits = readJavaScriptRuntimeLimits(preferences);
        List<ActionGroup> groups = readGroups(preferences);
        String json = readString(
                preferences,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_ACTIONS_JSON,
                null);
        List<SlotText> parsed = GboardTopRowSwipeSettingsPreviewData.parseActionsJson(
                json, groups, limits.timeoutMaxMs);
        if (parsed != null) {
            return parsed;
        }
        return GboardTopRowSwipeSettingsPreviewData.sanitizeDynamicActions(
                readLegacySlots(preferences, limits.timeoutMaxMs), groups, limits.timeoutMaxMs);
    }

    static String readJavaScriptStorageJson(Context context) {
        SharedPreferences preferences = preferences(context);
        ensureDefaults(preferences);
        return readJavaScriptStorageJson(preferences);
    }

    static String readJavaScriptStorageJson(SharedPreferences preferences) {
        if (preferences == null) {
            return "{}";
        }
        String json = readString(
                preferences,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_STORAGE_JSON,
                "{}");
        return GboardTopRowSwipeStorage.serializeJson(GboardTopRowSwipeStorage.parseJson(json));
    }

    static boolean readZhuyinEnabled(SharedPreferences preferences) {
        return readBoolean(
                preferences,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_ZHUYIN_ENABLED,
                GboardTopRowSwipeSettings.DEFAULT_ZHUYIN_ENABLED);
    }

    static boolean readEnglishQwertyEnabled(Context context) {
        SharedPreferences preferences = preferences(context);
        ensureDefaults(preferences);
        return readEnglishQwertyEnabled(preferences);
    }

    static boolean readEnglishQwertyEnabled(SharedPreferences preferences) {
        return readBoolean(
                preferences,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_ENGLISH_QWERTY_ENABLED,
                GboardTopRowSwipeSettings.DEFAULT_ENGLISH_QWERTY_ENABLED);
    }

    static String readGlobalJavaScript(Context context) {
        if (context == null) {
            return "";
        }
        SharedPreferences preferences = preferences(context);
        ensureDefaults(preferences);
        return readGlobalJavaScript(preferences);
    }

    static String readGlobalJavaScript(SharedPreferences preferences) {
        if (preferences == null) {
            return "";
        }
        return readGlobals(preferences).source;
    }

    static String defaultScriptName(Context context) {
        return GboardSettingsText.get(context, R.string.gboard_patches_top_row_default_group_name);
    }

    static QuickJsGlobals readGlobals(SharedPreferences preferences) {
        if (preferences == null) throw new IllegalStateException("Settings unavailable");
        return globalsFromValues(preferences.getAll());
    }

    private static QuickJsGlobals globalsFromValues(Map<String, ?> values) {
        Object raw = lookupValue(values, PREF_KEY_GLOBAL_SCRIPTS);
        if (raw instanceof String json) return QuickJsGlobals.parse(json);
        Object legacy = lookupValue(values, PREF_KEY_TOP_ROW_SWIPE_GLOBAL_JAVA_SCRIPT);
        if (raw != null || (legacy != null && !(legacy instanceof String))) {
            throw new IllegalArgumentException("Invalid global script settings");
        }
        return QuickJsGlobals.legacy((String) legacy, "Global");
    }

    static void putGlobals(SharedPreferences.Editor editor, QuickJsGlobals globals) {
        editor.putString(PREF_KEY_GLOBAL_SCRIPTS, globals.json(false))
                .remove(PREF_KEY_TOP_ROW_SWIPE_GLOBAL_JAVA_SCRIPT);
    }

    static void writeGlobals(Context context, QuickJsGlobals globals) {
        SharedPreferences.Editor editor = preferences(context).edit();
        putGlobals(editor, globals);
        editor.apply();
        scheduleLocalMirrorSync(context);
    }

    static JavaScriptRuntimeLimits readJavaScriptRuntimeLimits(Context context) {
        SharedPreferences preferences = preferences(context);
        ensureDefaults(preferences);
        return readJavaScriptRuntimeLimits(preferences);
    }

    static JavaScriptRuntimeLimits readJavaScriptRuntimeLimits(
            SharedPreferences preferences) {
        if (preferences == null) {
            return GboardTopRowSwipeSettingsPreviewData.defaultJavaScriptRuntimeLimits();
        }
        Map<String, ?> values = preferences.getAll();
        return javaScriptRuntimeLimitsFromValues(values);
    }

    static void writeEnabled(Context context, boolean enabled) {
        if (context == null) {
            return;
        }
        writeEnabled(preferences(context), enabled);
        scheduleLocalMirrorSync(context);
    }

    static void writeEnabled(SharedPreferences preferences, boolean enabled) {
        if (preferences == null) {
            return;
        }
        preferences.edit()
                .putBoolean(GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_ENABLED, enabled)
                .apply();
    }

    static void writeSwipeGestureEnabled(Context context, boolean enabled) {
        if (context == null) {
            return;
        }
        writeSwipeGestureEnabled(preferences(context), enabled);
        scheduleLocalMirrorSync(context);
    }

    static void writeSwipeGestureEnabled(SharedPreferences preferences, boolean enabled) {
        writeBoolean(
                preferences,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_GESTURE_ENABLED,
                enabled);
    }

    static void writeToolbarPanelEnabled(Context context, boolean enabled) {
        if (context == null) {
            return;
        }
        writeToolbarPanelEnabled(preferences(context), enabled);
        scheduleLocalMirrorSync(context);
    }

    static void writeToolbarPanelEnabled(SharedPreferences preferences, boolean enabled) {
        writeBoolean(
                preferences,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_TOOLBAR_PANEL_ENABLED,
                enabled);
    }

    static void writePanelAutoClose(Context context, boolean enabled) {
        if (context == null) {
            return;
        }
        writePanelAutoClose(preferences(context), enabled);
        scheduleLocalMirrorSync(context);
    }

    static void writePanelAutoClose(SharedPreferences preferences, boolean enabled) {
        writeBoolean(
                preferences,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_PANEL_AUTO_CLOSE,
                enabled);
    }

    static void writePanelColumns(Context context, int columns) {
        if (context == null) {
            return;
        }
        writePanelColumns(preferences(context), columns);
        scheduleLocalMirrorSync(context);
    }

    static void writePanelColumns(SharedPreferences preferences, int columns) {
        if (preferences == null) {
            return;
        }
        preferences.edit()
                .putInt(
                        GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_PANEL_COLUMNS,
                        GboardTopRowSwipeSettingsPreviewData.sanitizePanelColumns(columns))
                .apply();
    }

    static void writeGroups(Context context, List<ActionGroup> groups) {
        if (context == null) {
            return;
        }
        writeGroups(preferences(context), groups);
        scheduleLocalMirrorSync(context);
    }

    static void writeGroups(SharedPreferences preferences, List<ActionGroup> groups) {
        if (preferences == null) {
            return;
        }
        List<ActionGroup> sanitizedGroups =
                GboardTopRowSwipeSettingsPreviewData.sanitizeGroups(groups);
        int timeoutMaxMs = readJavaScriptRuntimeLimits(preferences).timeoutMaxMs;
        List<SlotText> actions = GboardTopRowSwipeSettingsPreviewData.sanitizeDynamicActions(
                readActions(preferences), sanitizedGroups, timeoutMaxMs);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putString(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_GROUPS_JSON,
                GboardTopRowSwipeSettingsPreviewData.serializeGroupsJson(sanitizedGroups));
        editor.putString(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_ACTIONS_JSON,
                GboardTopRowSwipeSettingsPreviewData.serializeActionsJson(
                        actions, sanitizedGroups, timeoutMaxMs));
        removeLegacyKeys(preferences, editor);
        editor.apply();
    }

    static void writeActions(Context context, List<SlotText> actions) {
        if (context == null) {
            return;
        }
        writeActions(preferences(context), actions);
        scheduleLocalMirrorSync(context);
    }

    static void writeActions(SharedPreferences preferences, List<SlotText> actions) {
        if (preferences == null) {
            return;
        }
        List<ActionGroup> groups = readGroups(preferences);
        int timeoutMaxMs = readJavaScriptRuntimeLimits(preferences).timeoutMaxMs;
        List<SlotText> sanitized = GboardTopRowSwipeSettingsPreviewData.sanitizeDynamicActions(
                actions, groups, timeoutMaxMs);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putString(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_ACTIONS_JSON,
                GboardTopRowSwipeSettingsPreviewData.serializeActionsJson(
                        sanitized, groups, timeoutMaxMs));
        removeLegacyKeys(preferences, editor);
        editor.apply();
    }

    static void writeJavaScriptStorageJson(Context context, String json) {
        if (context == null) {
            return;
        }
        // JS storage stays in the in-process preferences file.
        writeJavaScriptStorageJson(preferences(context), json);
    }

    static GboardTopRowSwipeStorage.EditResult editStorageEntry(Context context, String originalKey,
            String newKey, String value) {
        SharedPreferences prefs = preferences(context);
        if (prefs == null) return GboardTopRowSwipeStorage.EditResult.INVALID_KEY;
        synchronized (GboardTopRowSwipeStorage.class) {
            var latest = GboardTopRowSwipeStorage.parseJson(readJavaScriptStorageJson(prefs));
            if (newKey == null) {
                latest.remove(originalKey);
            } else {
                int limit = GboardTopRowSwipeSettings.readJavaScriptRuntimeLimits(prefs).storageLimitBytes;
                var result = GboardTopRowSwipeStorage.editEntry(latest, originalKey, newKey, value, limit);
                if (result != GboardTopRowSwipeStorage.EditResult.SAVED) return result;
            }
            writeJavaScriptStorageJson(prefs, GboardTopRowSwipeStorage.serializeJson(latest));
            return GboardTopRowSwipeStorage.EditResult.SAVED;
        }
    }

    static void mergeJavaScriptStorage(Context context, GboardTopRowSwipeStorage.Session session) {
        SharedPreferences prefs = preferences(context);
        if (!session.isDirty()) return;
        if (prefs == null) throw new IllegalStateException("Storage unavailable");
        synchronized (GboardTopRowSwipeStorage.class) {
            String current = readJavaScriptStorageJson(prefs);
            int limit = GboardTopRowSwipeSettings.readJavaScriptRuntimeLimits(prefs).storageLimitBytes;
            String merged = session.mergeInto(current, limit);
            if (merged == null) throw new IllegalStateException("Storage quota exceeded");
            if (!merged.equals(current) && !Thread.currentThread().isInterrupted()) {
                writeJavaScriptStorageJson(prefs, merged);
            }
        }
    }

    static void writeJavaScriptStorageJson(SharedPreferences preferences, String json) {
        if (preferences == null) {
            return;
        }
        String canonical = GboardTopRowSwipeStorage.serializeJson(
                GboardTopRowSwipeStorage.parseJson(json));
        synchronized (GboardTopRowSwipeStorage.class) {
            preferences.edit()
                    .putString(GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_STORAGE_JSON,
                            canonical)
                    .apply();
        }
    }

    static void clearJavaScriptStorage(Context context) {
        writeJavaScriptStorageJson(context, "{}");
    }

    static void clearJavaScriptStorage(SharedPreferences preferences) {
        writeJavaScriptStorageJson(preferences, "{}");
    }

    static void writeZhuyinEnabled(Context context, boolean enabled) {
        if (context == null) {
            return;
        }
        writeZhuyinEnabled(preferences(context), enabled);
        scheduleLocalMirrorSync(context);
    }

    static void writeZhuyinEnabled(SharedPreferences preferences, boolean enabled) {
        writeBoolean(
                preferences,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_ZHUYIN_ENABLED,
                enabled);
    }

    static void writeEnglishQwertyEnabled(Context context, boolean enabled) {
        if (context == null) {
            return;
        }
        writeEnglishQwertyEnabled(preferences(context), enabled);
        scheduleLocalMirrorSync(context);
    }

    static void writeEnglishQwertyEnabled(SharedPreferences preferences,
            boolean enabled) {
        writeBoolean(
                preferences,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_ENGLISH_QWERTY_ENABLED,
                enabled);
    }

    static void writeGlobalJavaScript(Context context, String globalJavaScript) {
        if (context == null) {
            return;
        }
        writeGlobalJavaScript(preferences(context), globalJavaScript);
        scheduleLocalMirrorSync(context);
    }

    static void writeGlobalJavaScript(SharedPreferences preferences,
            String globalJavaScript) {
        if (preferences == null) {
            return;
        }
        preferences.edit()
                .remove(PREF_KEY_GLOBAL_SCRIPTS)
                .putString(
                        GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_GLOBAL_JAVA_SCRIPT,
                        globalJavaScript != null ? globalJavaScript : "")
                .apply();
    }

    static void writeJavaScriptRuntimeLimits(Context context,
            JavaScriptRuntimeLimits javaScriptRuntimeLimits) {
        if (context == null) {
            return;
        }
        writeJavaScriptRuntimeLimits(preferences(context), javaScriptRuntimeLimits);
        scheduleLocalMirrorSync(context);
    }

    static void writeJavaScriptRuntimeLimits(SharedPreferences preferences,
            JavaScriptRuntimeLimits javaScriptRuntimeLimits) {
        if (preferences == null || javaScriptRuntimeLimits == null) {
            return;
        }
        JavaScriptRuntimeLimits sanitized =
                GboardTopRowSwipeSettingsPreviewData.sanitizeJavaScriptRuntimeLimits(
                        javaScriptRuntimeLimits);
        preferences.edit()
                .putInt(
                        GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_RESPONSE_BODY_LIMIT_BYTES,
                        sanitized.responseBodyLimitBytes)
                .putInt(
                        GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_TIMEOUT_MAX_MS,
                        sanitized.timeoutMaxMs)
                .putInt(
                        GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_MEMORY_LIMIT_BYTES,
                        sanitized.memoryLimitBytes)
                .putInt(
                        GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_MAX_STACK_BYTES,
                        sanitized.maxStackBytes)
                .putInt(
                        GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_STORAGE_LIMIT_BYTES,
                        sanitized.storageLimitBytes)
                .apply();
    }

    static List<SlotText> readSlots(Context context) {
        SharedPreferences preferences = preferences(context);
        ensureDefaults(preferences);
        return readSlots(preferences);
    }

    static List<SlotText> readSlots(SharedPreferences preferences) {
        if (preferences == null) {
            return GboardTopRowSwipeSettingsPreviewData.defaultSlots();
        }
        List<SlotText> actions = readActions(preferences);
        JavaScriptRuntimeLimits limits = readJavaScriptRuntimeLimits(preferences);
        return GboardTopRowSwipeSettingsPreviewData.sanitizeSlotTexts(
                actions, limits.timeoutMaxMs);
    }

    private static List<SlotText> readLegacySlots(SharedPreferences preferences,
            int timeoutMaxMs) {
        return readLegacySlotsFromMap(preferences.getAll(), timeoutMaxMs);
    }

    private static List<SlotText> readLegacySlotsFromMap(Map<String, ?> values,
            int timeoutMaxMs) {
        List<String> displays = new ArrayList<String>(GboardTopRowSwipeSettings.SLOT_COUNT);
        List<String> commits = new ArrayList<String>(GboardTopRowSwipeSettings.SLOT_COUNT);
        List<Boolean> isJavaScripts = new ArrayList<Boolean>(GboardTopRowSwipeSettings.SLOT_COUNT);
        List<String> scripts = new ArrayList<String>(GboardTopRowSwipeSettings.SLOT_COUNT);
        List<Integer> timeouts = new ArrayList<Integer>(GboardTopRowSwipeSettings.SLOT_COUNT);
        List<Boolean> autoUseAllInputs =
                new ArrayList<Boolean>(GboardTopRowSwipeSettings.SLOT_COUNT);
        for (int index = 0; index < GboardTopRowSwipeSettings.SLOT_COUNT; index++) {
            displays.add(stringFromMap(
                    values,
                    GboardTopRowSwipeSettingsPreviewData.displayPreferenceKey(index),
                    null));
            commits.add(stringFromMap(
                    values,
                    GboardTopRowSwipeSettingsPreviewData.commitPreferenceKey(index),
                    null));
            isJavaScripts.add(booleanValue(
                    values.get(GboardTopRowSwipeSettingsPreviewData
                            .isJavaScriptPreferenceKey(index))));
            scripts.add(stringFromMap(
                    values,
                    GboardTopRowSwipeSettingsPreviewData.scriptPreferenceKey(index),
                    null));
            timeouts.add(integerValue(
                    values.get(GboardTopRowSwipeSettingsPreviewData.timeoutPreferenceKey(index))));
            autoUseAllInputs.add(booleanValue(
                    values.get(GboardTopRowSwipeSettingsPreviewData
                            .autoUseAllInputPreferenceKey(index))));
        }
        return GboardTopRowSwipeSettingsPreviewData.sanitizeSlots(
                displays,
                commits,
                isJavaScripts,
                scripts,
                timeouts,
                autoUseAllInputs,
                timeoutMaxMs);
    }

    static void writeMirroredLegacySlots(SharedPreferences.Editor editor,
            List<SlotText> actions, int timeoutMaxMs) {
        List<SlotText> mirrored = GboardTopRowSwipeSettingsPreviewData.sanitizeSlotTexts(
                actions, timeoutMaxMs);
        for (int index = 0; index < GboardTopRowSwipeSettings.SLOT_COUNT; index++) {
            SlotText slot = mirrored.get(index);
            editor.putString(
                    GboardTopRowSwipeSettingsPreviewData.displayPreferenceKey(index),
                    slot.displayText);
            editor.putString(
                    GboardTopRowSwipeSettingsPreviewData.commitPreferenceKey(index),
                    slot.commitText);
            editor.putBoolean(
                    GboardTopRowSwipeSettingsPreviewData.isJavaScriptPreferenceKey(index),
                    slot.isJavaScript);
            editor.putString(
                    GboardTopRowSwipeSettingsPreviewData.scriptPreferenceKey(index),
                    slot.scriptText);
            editor.putInt(
                    GboardTopRowSwipeSettingsPreviewData.timeoutPreferenceKey(index),
                    slot.timeoutMs);
            editor.putBoolean(
                    GboardTopRowSwipeSettingsPreviewData.autoUseAllInputPreferenceKey(index),
                    slot.isJavaScript && slot.autoUseAllInput);
        }
    }

    static RuntimeSettings readStrictRuntimeSettings(Context context) {
        if (context == null) {
            return unavailableRuntimeSettings();
        }
        return readStrictRuntimeSettings(preferences(context));
    }

    static RuntimeSettings readStrictRuntimeSettings(SharedPreferences preferences) {
        if (preferences == null) {
            return unavailableRuntimeSettings();
        }
        return strictRuntimeSettingsFromValues(preferences.getAll());
    }

    static RuntimeSettings strictRuntimeSettingsFromValues(Map<String, ?> values) {
        if (values == null) {
            return unavailableRuntimeSettings();
        }
        Boolean enabled = strictBooleanValue(
                lookupValue(values, GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_ENABLED));
        if (enabled == null) {
            return unavailableRuntimeSettings();
        }
        Boolean toolbarPanelEnabled = strictOptionalBooleanValue(
                values,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_TOOLBAR_PANEL_ENABLED,
                GboardTopRowSwipeSettings.DEFAULT_TOOLBAR_PANEL_ENABLED);
        Boolean panelAutoClose = strictOptionalBooleanValue(
                values,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_PANEL_AUTO_CLOSE,
                GboardTopRowSwipeSettings.DEFAULT_PANEL_AUTO_CLOSE);
        Integer panelColumns = strictOptionalIntegerValue(
                values,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_PANEL_COLUMNS,
                GboardTopRowSwipeSettings.DEFAULT_PANEL_COLUMNS);
        String globalJavaScript;
        try {
            globalJavaScript = globalsFromValues(values).source;
        } catch (IllegalArgumentException invalid) {
            return unavailableRuntimeSettings();
        }
        JavaScriptRuntimeLimits javaScriptRuntimeLimits =
                strictJavaScriptRuntimeLimitsFromValues(values);
        if (toolbarPanelEnabled == null
                || panelAutoClose == null
                || panelColumns == null
                || javaScriptRuntimeLimits == null) {
            return unavailableRuntimeSettings();
        }
        Object rawGroupsJson = lookupValue(
                values, GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_GROUPS_JSON);
        if (rawGroupsJson != null && !(rawGroupsJson instanceof String)) {
            return unavailableRuntimeSettings();
        }
        Object rawActionsJson = lookupValue(
                values, GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_ACTIONS_JSON);
        if (rawActionsJson != null && !(rawActionsJson instanceof String)) {
            return unavailableRuntimeSettings();
        }
        List<ActionGroup> groups = GboardTopRowSwipeSettingsPreviewData.parseGroupsJson(
                rawGroupsJson instanceof String s ? s : null);
        List<SlotText> parsedActions = GboardTopRowSwipeSettingsPreviewData.parseActionsJson(
                rawActionsJson instanceof String s ? s : null,
                groups,
                javaScriptRuntimeLimits.timeoutMaxMs);
        List<SlotText> actions;
        if (parsedActions != null) {
            actions = parsedActions;
        } else {
            boolean hasLegacySlot = false;
            for (String key : values.keySet()) {
                if (GboardTopRowSwipeSettings.isLegacySlotPreferenceKey(key)) {
                    hasLegacySlot = true;
                    break;
                }
            }
            List<SlotText> fallback = hasLegacySlot
                    ? readLegacySlotsFromMap(values, javaScriptRuntimeLimits.timeoutMaxMs)
                    : GboardTopRowSwipeSettingsPreviewData.defaultSlots();
            actions = GboardTopRowSwipeSettingsPreviewData.sanitizeDynamicActions(
                    fallback, groups, javaScriptRuntimeLimits.timeoutMaxMs);
        }
        List<SlotText> slots = GboardTopRowSwipeSettingsPreviewData.sanitizeSlotTexts(
                actions, javaScriptRuntimeLimits.timeoutMaxMs);
        return new RuntimeSettings(
                true,
                enabled.booleanValue(),
                false,
                toolbarPanelEnabled.booleanValue(),
                panelAutoClose.booleanValue(),
                GboardTopRowSwipeSettingsPreviewData.sanitizePanelColumns(panelColumns.intValue()),
                false,
                false,
                Boolean.TRUE.equals(strictBooleanValue(lookupValue(values,
                        GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_DEBUG_ERRORS))),
                globalJavaScript,
                javaScriptRuntimeLimits,
                groups,
                Collections.unmodifiableList(slots),
                Collections.unmodifiableList(actions));
    }

    static void writeSlot(Context context, int index, SlotText slot) {
        if (context == null) {
            return;
        }
        writeSlot(preferences(context), index, slot);
        scheduleLocalMirrorSync(context);
    }

    static void writeSlot(SharedPreferences preferences, int index, SlotText slot) {
        if (preferences == null || index < 0
                || index >= GboardTopRowSwipeSettings.SLOT_COUNT || slot == null) {
            return;
        }
        List<String> displays =
                new ArrayList<String>(Collections.nCopies(GboardTopRowSwipeSettings.SLOT_COUNT, null));
        List<String> commits =
                new ArrayList<String>(Collections.nCopies(GboardTopRowSwipeSettings.SLOT_COUNT, null));
        List<Boolean> isJavaScripts =
                new ArrayList<Boolean>(Collections.nCopies(GboardTopRowSwipeSettings.SLOT_COUNT, null));
        List<String> scripts =
                new ArrayList<String>(Collections.nCopies(GboardTopRowSwipeSettings.SLOT_COUNT, null));
        List<Integer> timeouts =
                new ArrayList<Integer>(Collections.nCopies(GboardTopRowSwipeSettings.SLOT_COUNT, null));
        List<Boolean> autoUseAllInputs =
                new ArrayList<Boolean>(Collections.nCopies(GboardTopRowSwipeSettings.SLOT_COUNT, null));
        displays.set(index, slot.displayText);
        commits.set(index, slot.commitText);
        isJavaScripts.set(index, Boolean.valueOf(slot.isJavaScript));
        scripts.set(index, slot.scriptText);
        timeouts.set(index, Integer.valueOf(slot.timeoutMs));
        autoUseAllInputs.set(index, Boolean.valueOf(slot.autoUseAllInput));
        int timeoutMaxMs = readJavaScriptRuntimeLimits(preferences).timeoutMaxMs;
        SlotText sanitized = GboardTopRowSwipeSettingsPreviewData.sanitizeSlots(
                displays,
                commits,
                isJavaScripts,
                scripts,
                timeouts,
                autoUseAllInputs,
                timeoutMaxMs).get(index);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putString(
                GboardTopRowSwipeSettingsPreviewData.displayPreferenceKey(index),
                sanitized.displayText);
        editor.putString(
                GboardTopRowSwipeSettingsPreviewData.commitPreferenceKey(index),
                sanitized.commitText);
        editor.putBoolean(
                GboardTopRowSwipeSettingsPreviewData.isJavaScriptPreferenceKey(index),
                sanitized.isJavaScript);
        editor.putString(
                GboardTopRowSwipeSettingsPreviewData.scriptPreferenceKey(index),
                sanitized.scriptText);
        editor.putInt(
                GboardTopRowSwipeSettingsPreviewData.timeoutPreferenceKey(index),
                sanitized.timeoutMs);
        editor.putBoolean(
                GboardTopRowSwipeSettingsPreviewData.autoUseAllInputPreferenceKey(index),
                sanitized.isJavaScript && sanitized.autoUseAllInput);
        if (preferences.contains(GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_ACTIONS_JSON)) {
            List<ActionGroup> groups = readGroups(preferences);
            List<SlotText> actions = new ArrayList<SlotText>(readActions(preferences));
            if (index < actions.size()) {
                SlotText existing = actions.get(index);
                actions.set(index, new SlotText(
                        existing.id,
                        slot.groupId != null && !slot.groupId.isEmpty()
                                ? slot.groupId : existing.groupId,
                        sanitized.displayText,
                        sanitized.commitText,
                        sanitized.isJavaScript,
                        sanitized.scriptText,
                        sanitized.timeoutMs,
                        sanitized.autoUseAllInput,
                        sanitized.showInToolbar,
                        sanitized.toolbarIcon,
                        sanitized.toolbarLabel));
                editor.putString(
                        GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_ACTIONS_JSON,
                        GboardTopRowSwipeSettingsPreviewData.serializeActionsJson(
                                actions, groups, timeoutMaxMs));
            }
        }
        editor.apply();
    }

    static void writeSlots(Context context, List<SlotText> slots) {
        if (context == null) {
            return;
        }
        writeSlots(preferences(context), slots);
        scheduleLocalMirrorSync(context);
    }

    static void writeSlots(SharedPreferences preferences, List<SlotText> slots) {
        if (preferences == null) {
            return;
        }
        int timeoutMaxMs = readJavaScriptRuntimeLimits(preferences).timeoutMaxMs;
        List<SlotText> sanitized = GboardTopRowSwipeSettingsPreviewData.sanitizeSlotTexts(
                slots,
                timeoutMaxMs);
        SharedPreferences.Editor editor = preferences.edit();
        for (int index = 0; index < GboardTopRowSwipeSettings.SLOT_COUNT; index++) {
            SlotText slot = sanitized.get(index);
            editor.putString(
                    GboardTopRowSwipeSettingsPreviewData.displayPreferenceKey(index),
                    slot.displayText);
            editor.putString(
                    GboardTopRowSwipeSettingsPreviewData.commitPreferenceKey(index),
                    slot.commitText);
            editor.putBoolean(
                    GboardTopRowSwipeSettingsPreviewData.isJavaScriptPreferenceKey(index),
                    slot.isJavaScript);
            editor.putString(
                    GboardTopRowSwipeSettingsPreviewData.scriptPreferenceKey(index),
                    slot.scriptText);
            editor.putInt(
                    GboardTopRowSwipeSettingsPreviewData.timeoutPreferenceKey(index),
                    slot.timeoutMs);
            editor.putBoolean(
                    GboardTopRowSwipeSettingsPreviewData.autoUseAllInputPreferenceKey(index),
                    slot.isJavaScript && slot.autoUseAllInput);
        }
        if (preferences.contains(GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_ACTIONS_JSON)) {
            List<ActionGroup> groups = readGroups(preferences);
            editor.putString(
                    GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_ACTIONS_JSON,
                    GboardTopRowSwipeSettingsPreviewData.serializeActionsJson(
                            sanitized, groups, timeoutMaxMs));
        }
        editor.apply();
    }

    static void resetSlot(Context context, int index) {
        if (context == null) {
            return;
        }
        resetSlot(preferences(context), index);
        scheduleLocalMirrorSync(context);
    }

    static void resetSlot(SharedPreferences preferences, int index) {
        if (preferences == null || index < 0 || index >= GboardTopRowSwipeSettings.SLOT_COUNT) {
            return;
        }
        writeSlot(preferences, index, GboardTopRowSwipeSettingsPreviewData.defaultSlot(index));
    }

    static void resetGroupSlots(Context context, String groupId) {
        if (context == null) {
            return;
        }
        resetGroupSlots(preferences(context), groupId);
        scheduleLocalMirrorSync(context);
    }

    static void resetGroupSlots(SharedPreferences preferences, String groupId) {
        if (preferences == null || groupId == null || groupId.trim().isEmpty()) {
            return;
        }
        String targetGroupId = groupId.trim();
        List<ActionGroup> groups = readGroups(preferences);
        boolean groupExists = false;
        for (ActionGroup group : groups) {
            if (group != null && targetGroupId.equals(group.id)) {
                groupExists = true;
                break;
            }
        }
        if (!groupExists) {
            return;
        }
        List<SlotText> existingActions = readActions(preferences);
        List<SlotText> updatedActions = new ArrayList<SlotText>();
        Set<String> usedIds = new HashSet<String>();
        for (SlotText action : existingActions) {
            if (action != null && !targetGroupId.equals(action.groupId)) {
                updatedActions.add(action);
                if (action.id != null && !action.id.isEmpty()) {
                    usedIds.add(action.id);
                }
            }
        }
        if (GboardTopRowSwipeSettings.DEFAULT_GROUP_ID.equals(targetGroupId)) {
            List<SlotText> defaults = GboardTopRowSwipeSettingsPreviewData.defaultSlots();
            int nextSeq = 1;
            for (SlotText defaultSlot : defaults) {
                String slotId = defaultSlot.id;
                if (slotId == null || slotId.isEmpty() || !usedIds.add(slotId)) {
                    while (true) {
                        String candidate = "slot_" + (nextSeq < 10 ? "0" + nextSeq : nextSeq);
                        nextSeq++;
                        if (usedIds.add(candidate)) {
                            slotId = candidate;
                            break;
                        }
                    }
                }
                updatedActions.add(defaultSlot.withId(slotId));
            }
        }
        writeActions(preferences, updatedActions.isEmpty()
                ? GboardTopRowSwipeSettingsPreviewData.defaultSlots() : updatedActions);
    }

    static void resetSlots(Context context) {
        resetGroupSlots(context, GboardTopRowSwipeSettings.DEFAULT_GROUP_ID);
    }

    static void resetSlots(SharedPreferences preferences) {
        resetGroupSlots(preferences, GboardTopRowSwipeSettings.DEFAULT_GROUP_ID);
    }

    static void initializeRemoteSync(Context context) {
        // In-process runtime reads local SharedPreferences directly.
    }

    static void scheduleLocalMirrorSync(Context context) {
        // In-process runtime reads local SharedPreferences directly.
    }

    static boolean syncLocalMirrorToRemote(Context context) {
        return true;
    }

    static boolean copyToRemotePreferences(SharedPreferences localPreferences,
            SharedPreferences remotePreferences) {
        if (localPreferences == null || remotePreferences == null) {
            return false;
        }
        Map<String, ?> values = localPreferences.getAll();
        RuntimeSettings runtimeSettings = strictRuntimeSettingsFromValues(values);
        if (!runtimeSettings.available) {
            return false;
        }
        Map<String, String> desired = new java.util.LinkedHashMap<>(16);
        desired.put(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_ENABLED,
                Boolean.toString(runtimeSettings.enabled));
        desired.put(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_TOOLBAR_PANEL_ENABLED,
                Boolean.toString(runtimeSettings.toolbarPanelEnabled));
        desired.put(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_PANEL_AUTO_CLOSE,
                Boolean.toString(runtimeSettings.panelAutoClose));
        desired.put(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_PANEL_COLUMNS,
                Integer.toString(runtimeSettings.panelColumns));
        desired.put(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_GROUPS_JSON,
                GboardTopRowSwipeSettingsPreviewData.serializeGroupsJson(runtimeSettings.groups));
        desired.put(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_ACTIONS_JSON,
                GboardTopRowSwipeSettingsPreviewData.serializeActionsJson(
                        runtimeSettings.actions,
                        runtimeSettings.groups,
                        runtimeSettings.javaScriptRuntimeLimits.timeoutMaxMs));
        desired.put(
                GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_DEBUG_ERRORS,
                Boolean.toString(runtimeSettings.debugErrors));
        if (values.containsKey(PREF_KEY_GLOBAL_SCRIPTS)) {
            desired.put(PREF_KEY_GLOBAL_SCRIPTS, globalsFromValues(values).json(true));
        } else {
            desired.put(PREF_KEY_TOP_ROW_SWIPE_GLOBAL_JAVA_SCRIPT, runtimeSettings.globalJavaScript);
        }
        desired.put(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_RESPONSE_BODY_LIMIT_BYTES,
                Integer.toString(runtimeSettings.javaScriptRuntimeLimits.responseBodyLimitBytes));
        desired.put(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_TIMEOUT_MAX_MS,
                Integer.toString(runtimeSettings.javaScriptRuntimeLimits.timeoutMaxMs));
        desired.put(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_MEMORY_LIMIT_BYTES,
                Integer.toString(runtimeSettings.javaScriptRuntimeLimits.memoryLimitBytes));
        desired.put(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_MAX_STACK_BYTES,
                Integer.toString(runtimeSettings.javaScriptRuntimeLimits.maxStackBytes));
        desired.put(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_STORAGE_LIMIT_BYTES,
                Integer.toString(runtimeSettings.javaScriptRuntimeLimits.storageLimitBytes));
        try {
            Map<String, ?> existing = remotePreferences.getAll();
            if (existing != null && existing.equals(desired)) {
                return true;
            }
        } catch (Throwable ignored) {
        }
        SharedPreferences.Editor editor = remotePreferences.edit().clear();
        for (Map.Entry<String, String> entry : desired.entrySet()) {
            editor.putString(entry.getKey(), entry.getValue());
        }
        return editor.commit();
    }

    private static RuntimeSettings unavailableRuntimeSettings() {
        return new RuntimeSettings(
                false,
                false,
                false,
                false,
                "",
                GboardTopRowSwipeSettingsPreviewData.defaultJavaScriptRuntimeLimits(),
                Collections.emptyList());
    }

    private static Object lookupValue(Map<String, ?> values, String key) {
        if (values == null || key == null) {
            return null;
        }
        if (values.containsKey(key)) {
            return values.get(key);
        }
        String legacy = GboardTopRowSwipeSettings.legacyPreferenceKey(key);
        if (legacy != null && values.containsKey(legacy)) {
            return values.get(legacy);
        }
        return null;
    }

    private static boolean hasKey(Map<String, ?> values, String key) {
        if (values == null || key == null) {
            return false;
        }
        if (values.containsKey(key)) {
            return true;
        }
        String legacy = GboardTopRowSwipeSettings.legacyPreferenceKey(key);
        return legacy != null && values.containsKey(legacy);
    }

    private static boolean readBoolean(SharedPreferences preferences, String key,
            boolean defaultValue) {
        if (preferences == null) {
            return defaultValue;
        }
        Object value = lookupValue(preferences.getAll(), key);
        if (value instanceof Boolean booleanValue) {
            return booleanValue;
        }
        if (value instanceof String stringValue) {
            return Boolean.parseBoolean(stringValue);
        }
        return defaultValue;
    }

    private static void writeBoolean(SharedPreferences preferences, String key,
            boolean enabled) {
        if (preferences == null) {
            return;
        }
        preferences.edit()
                .putBoolean(key, enabled)
                .apply();
    }

    private static Boolean strictOptionalBooleanValue(Map<String, ?> values,
            String key, boolean defaultValue) {
        if (!hasKey(values, key)) {
            return Boolean.valueOf(defaultValue);
        }
        return strictBooleanValue(lookupValue(values, key));
    }

    private static Boolean strictBooleanValue(Object value) {
        if (value instanceof Boolean booleanValue) {
            return booleanValue;
        }
        if (value instanceof String stringValue) {
            String normalized = stringValue.trim();
            if ("true".equalsIgnoreCase(normalized)) {
                return Boolean.TRUE;
            }
            if ("false".equalsIgnoreCase(normalized)) {
                return Boolean.FALSE;
            }
        }
        return null;
    }

    private static Boolean booleanValue(Object value) {
        return strictBooleanValue(value);
    }

    private static String strictTextValue(Object value) {
        if (!(value instanceof String stringValue)) {
            return null;
        }
        String trimmed = stringValue.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String strictStringValue(Object value) {
        return value instanceof String stringValue ? stringValue : null;
    }

    private static Integer strictIntegerValue(Object value) {
        return integerValue(value);
    }

    private static JavaScriptRuntimeLimits javaScriptRuntimeLimitsFromValues(
            Map<String, ?> values) {
        if (values == null) {
            return GboardTopRowSwipeSettingsPreviewData.defaultJavaScriptRuntimeLimits();
        }
        Integer responseBody = integerValue(lookupValue(
                values,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_RESPONSE_BODY_LIMIT_BYTES));
        Integer timeoutMax = integerValue(lookupValue(
                values,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_TIMEOUT_MAX_MS));
        Integer memoryLimit = integerValue(lookupValue(
                values,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_MEMORY_LIMIT_BYTES));
        Integer maxStack = integerValue(lookupValue(
                values,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_MAX_STACK_BYTES));
        Integer storageLimit = integerValue(lookupValue(
                values,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_STORAGE_LIMIT_BYTES));
        return GboardTopRowSwipeSettingsPreviewData.sanitizeJavaScriptRuntimeLimits(
                new JavaScriptRuntimeLimits(
                        responseBody != null
                                ? responseBody.intValue()
                                : GboardTopRowSwipeSettings.DEFAULT_RESPONSE_BODY_LIMIT_BYTES,
                        timeoutMax != null
                                ? timeoutMax.intValue()
                                : GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MAX_MS,
                        memoryLimit != null
                                ? memoryLimit.intValue()
                                : GboardTopRowSwipeSettings.DEFAULT_MEMORY_LIMIT_BYTES,
                        maxStack != null
                                ? maxStack.intValue()
                                : GboardTopRowSwipeSettings.DEFAULT_MAX_STACK_BYTES,
                        storageLimit != null
                                ? storageLimit.intValue()
                                : GboardTopRowSwipeSettings.DEFAULT_STORAGE_LIMIT_BYTES));
    }

    private static JavaScriptRuntimeLimits strictJavaScriptRuntimeLimitsFromValues(
            Map<String, ?> values) {
        Integer responseBodyLimitBytes = strictOptionalIntegerValue(
                values,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_RESPONSE_BODY_LIMIT_BYTES,
                GboardTopRowSwipeSettings.DEFAULT_RESPONSE_BODY_LIMIT_BYTES);
        Integer timeoutMaxMs = strictOptionalIntegerValue(
                values,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_TIMEOUT_MAX_MS,
                GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MAX_MS);
        Integer memoryLimitBytes = strictOptionalIntegerValue(
                values,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_MEMORY_LIMIT_BYTES,
                GboardTopRowSwipeSettings.DEFAULT_MEMORY_LIMIT_BYTES);
        Integer maxStackBytes = strictOptionalIntegerValue(
                values,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_MAX_STACK_BYTES,
                GboardTopRowSwipeSettings.DEFAULT_MAX_STACK_BYTES);
        Integer storageLimitBytes = strictOptionalIntegerValue(
                values,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_STORAGE_LIMIT_BYTES,
                GboardTopRowSwipeSettings.DEFAULT_STORAGE_LIMIT_BYTES);
        if (responseBodyLimitBytes == null
                || timeoutMaxMs == null
                || memoryLimitBytes == null
                || maxStackBytes == null
                || storageLimitBytes == null) {
            return null;
        }
        return GboardTopRowSwipeSettingsPreviewData.sanitizeJavaScriptRuntimeLimits(
                new JavaScriptRuntimeLimits(
                        responseBodyLimitBytes.intValue(),
                        timeoutMaxMs.intValue(),
                        memoryLimitBytes.intValue(),
                        maxStackBytes.intValue(),
                        storageLimitBytes.intValue()));
    }

    private static SharedPreferences.Editor ensureEditor(SharedPreferences.Editor editor,
            SharedPreferences preferences) {
        return editor != null ? editor : preferences.edit();
    }

    private static Integer strictOptionalIntegerValue(Map<String, ?> values, String key,
            int defaultValue) {
        if (!hasKey(values, key)) {
            return Integer.valueOf(defaultValue);
        }
        return strictIntegerValue(lookupValue(values, key));
    }

    private static Integer integerValue(Object value) {
        if (value instanceof Long longValue) {
            long rawValue = longValue.longValue();
            if (rawValue < Integer.MIN_VALUE || rawValue > Integer.MAX_VALUE) {
                return null;
            }
            return Integer.valueOf((int) rawValue);
        }
        if (value instanceof Number numberValue) {
            double rawValue = numberValue.doubleValue();
            if (!Double.isFinite(rawValue) || rawValue != Math.rint(rawValue)
                    || rawValue < Integer.MIN_VALUE || rawValue > Integer.MAX_VALUE) {
                return null;
            }
            return Integer.valueOf((int) rawValue);
        }
        if (value instanceof String stringValue) {
            try {
                return Integer.valueOf(Integer.parseInt(stringValue.trim()));
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private static String readString(SharedPreferences preferences, String key,
            String defaultValue) {
        if (preferences == null) {
            return defaultValue;
        }
        return stringFromMap(preferences.getAll(), key, defaultValue);
    }

    private static String stringFromMap(Map<String, ?> values, String key,
            String defaultValue) {
        Object value = lookupValue(values, key);
        if (value instanceof String stringValue) {
            return stringValue;
        }
        if (value instanceof Number number) {
            return Long.toString(number.longValue());
        }
        if (value instanceof Boolean booleanValue) {
            return Boolean.toString(booleanValue);
        }
        return defaultValue;
    }

    private static Context resolveLookupContext(Context context) {
        if (context == null) {
            return null;
        }
        try {
            Context applicationContext = context.getApplicationContext();
            return applicationContext != null ? applicationContext : context;
        } catch (Throwable ignored) {
            return context;
        }
    }
}
