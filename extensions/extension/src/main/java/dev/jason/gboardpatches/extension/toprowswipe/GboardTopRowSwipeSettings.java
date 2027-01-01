package dev.jason.gboardpatches.extension.toprowswipe;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Collections;
import java.util.List;
import java.util.Map;

public class GboardTopRowSwipeSettings {
    public static final int SLOT_COUNT = 10;
    public static final String DEFAULT_GROUP_ID = "default";
    public static final int MAX_GROUP_COUNT = 12;
    public static final int MAX_ACTION_COUNT = 100;
    public static final int DEFAULT_PANEL_COLUMNS = 5;
    public static final int MIN_PANEL_COLUMNS = 1;
    public static final int MAX_PANEL_COLUMNS = 10;
    public static final boolean DEFAULT_ENABLED = true;
    public static final boolean DEFAULT_SWIPE_GESTURE_ENABLED = true;
    public static final boolean DEFAULT_TOOLBAR_PANEL_ENABLED = true;
    public static final boolean DEFAULT_PANEL_AUTO_CLOSE = true;
    public static final boolean DEFAULT_ZHUYIN_ENABLED = true;
    public static final boolean DEFAULT_ENGLISH_QWERTY_ENABLED = true;
    public static final int DEFAULT_TIMEOUT_MS = 1000;
    public static final int MIN_TIMEOUT_MS = 1;
    public static final int MAX_TIMEOUT_MS = 30000;
    public static final int DEFAULT_RESPONSE_BODY_LIMIT_BYTES = 1024 * 1024;
    public static final int MIN_RESPONSE_BODY_LIMIT_BYTES = 4 * 1024;
    public static final int MAX_RESPONSE_BODY_LIMIT_BYTES = 16 * 1024 * 1024;
    public static final int DEFAULT_TIMEOUT_MAX_MS = 30000;
    public static final int MIN_TIMEOUT_MAX_MS = 1;
    public static final int DEFAULT_MEMORY_LIMIT_BYTES = 8 * 1024 * 1024;
    public static final int MIN_MEMORY_LIMIT_BYTES = 1024 * 1024;
    public static final int MAX_MEMORY_LIMIT_BYTES = 64 * 1024 * 1024;
    public static final int DEFAULT_MAX_STACK_BYTES = 512 * 1024;
    public static final int MIN_MAX_STACK_BYTES = 64 * 1024;
    public static final int MAX_MAX_STACK_BYTES = 4 * 1024 * 1024;
    public static final int DEFAULT_STORAGE_LIMIT_BYTES =
            GboardTopRowSwipeStorage.DEFAULT_LIMIT_BYTES;
    public static final int MIN_STORAGE_LIMIT_BYTES =
            GboardTopRowSwipeStorage.MIN_LIMIT_BYTES;
    public static final int MAX_STORAGE_LIMIT_BYTES =
            GboardTopRowSwipeStorage.MAX_LIMIT_BYTES;

    public static final String PREF_FILE = "gboard_top_row_swipe_settings";
    public static final String PREF_PREFIX = "pref_snippets_scripts_";
    public static final String LEGACY_PREF_PREFIX = "pref_top_row_swipe_";

    public static final String PREF_KEY_SNIPPETS_SCRIPTS_ENABLED =
            "pref_snippets_scripts_enabled";
    public static final String PREF_KEY_SNIPPETS_SCRIPTS_TOOLBAR_PANEL_ENABLED =
            "pref_snippets_scripts_toolbar_panel_enabled";
    public static final String PREF_KEY_SNIPPETS_SCRIPTS_PANEL_AUTO_CLOSE =
            "pref_snippets_scripts_panel_auto_close";
    public static final String PREF_KEY_SNIPPETS_SCRIPTS_PANEL_COLUMNS =
            "pref_snippets_scripts_panel_columns";
    public static final String PREF_KEY_SNIPPETS_SCRIPTS_GROUPS_JSON =
            "pref_snippets_scripts_groups_json";
    public static final String PREF_KEY_SNIPPETS_SCRIPTS_ACTIONS_JSON =
            "pref_snippets_scripts_actions_json";
    public static final String PREF_KEY_SNIPPETS_SCRIPTS_DEBUG_ERRORS =
            "pref_snippets_scripts_debug_errors";
    public static final String PREF_KEY_GLOBAL_SCRIPTS = "pref_snippets_scripts_global_scripts_json";
    public static final String PREF_KEY_SNIPPETS_SCRIPTS_GLOBAL_JAVA_SCRIPT =
            "pref_snippets_scripts_global_java_script";
    public static final String PREF_KEY_SNIPPETS_SCRIPTS_JS_RESPONSE_BODY_LIMIT_BYTES =
            "pref_snippets_scripts_js_response_body_limit_bytes";
    public static final String PREF_KEY_SNIPPETS_SCRIPTS_JS_TIMEOUT_MAX_MS =
            "pref_snippets_scripts_js_timeout_max_ms";
    public static final String PREF_KEY_SNIPPETS_SCRIPTS_JS_MEMORY_LIMIT_BYTES =
            "pref_snippets_scripts_js_memory_limit_bytes";
    public static final String PREF_KEY_SNIPPETS_SCRIPTS_JS_MAX_STACK_BYTES =
            "pref_snippets_scripts_js_max_stack_bytes";
    public static final String PREF_KEY_SNIPPETS_SCRIPTS_JS_STORAGE_LIMIT_BYTES =
            "pref_snippets_scripts_js_storage_limit_bytes";
    public static final String PREF_KEY_SNIPPETS_SCRIPTS_JS_STORAGE_JSON =
            "pref_snippets_scripts_js_storage_json";

    public static final String PREF_KEY_TOP_ROW_SWIPE_ENABLED =
            PREF_KEY_SNIPPETS_SCRIPTS_ENABLED;
    public static final String PREF_KEY_TOP_ROW_SWIPE_GESTURE_ENABLED =
            "pref_top_row_swipe_gesture_enabled";
    public static final String PREF_KEY_TOP_ROW_SWIPE_TOOLBAR_PANEL_ENABLED =
            PREF_KEY_SNIPPETS_SCRIPTS_TOOLBAR_PANEL_ENABLED;
    public static final String PREF_KEY_TOP_ROW_SWIPE_PANEL_AUTO_CLOSE =
            PREF_KEY_SNIPPETS_SCRIPTS_PANEL_AUTO_CLOSE;
    public static final String PREF_KEY_TOP_ROW_SWIPE_PANEL_COLUMNS =
            PREF_KEY_SNIPPETS_SCRIPTS_PANEL_COLUMNS;
    public static final String PREF_KEY_TOP_ROW_SWIPE_GROUPS_JSON =
            PREF_KEY_SNIPPETS_SCRIPTS_GROUPS_JSON;
    public static final String PREF_KEY_TOP_ROW_SWIPE_ACTIONS_JSON =
            PREF_KEY_SNIPPETS_SCRIPTS_ACTIONS_JSON;
    public static final String PREF_KEY_TOP_ROW_SWIPE_ZHUYIN_ENABLED =
            "pref_top_row_swipe_zhuyin_enabled";
    public static final String PREF_KEY_TOP_ROW_SWIPE_ENGLISH_QWERTY_ENABLED =
            "pref_top_row_swipe_english_qwerty_enabled";
    public static final String PREF_KEY_TOP_ROW_SWIPE_GLOBAL_JAVA_SCRIPT =
            PREF_KEY_SNIPPETS_SCRIPTS_GLOBAL_JAVA_SCRIPT;
    public static final String PREF_KEY_TOP_ROW_SWIPE_JS_RESPONSE_BODY_LIMIT_BYTES =
            PREF_KEY_SNIPPETS_SCRIPTS_JS_RESPONSE_BODY_LIMIT_BYTES;
    public static final String PREF_KEY_TOP_ROW_SWIPE_JS_TIMEOUT_MAX_MS =
            PREF_KEY_SNIPPETS_SCRIPTS_JS_TIMEOUT_MAX_MS;
    public static final String PREF_KEY_TOP_ROW_SWIPE_JS_MEMORY_LIMIT_BYTES =
            PREF_KEY_SNIPPETS_SCRIPTS_JS_MEMORY_LIMIT_BYTES;
    public static final String PREF_KEY_TOP_ROW_SWIPE_JS_MAX_STACK_BYTES =
            PREF_KEY_SNIPPETS_SCRIPTS_JS_MAX_STACK_BYTES;
    public static final String PREF_KEY_TOP_ROW_SWIPE_JS_STORAGE_LIMIT_BYTES =
            PREF_KEY_SNIPPETS_SCRIPTS_JS_STORAGE_LIMIT_BYTES;
    public static final String PREF_KEY_TOP_ROW_SWIPE_JS_STORAGE_JSON =
            PREF_KEY_SNIPPETS_SCRIPTS_JS_STORAGE_JSON;

    public static boolean isObsoleteSwipePreferenceKey(String key) {
        if (key == null) {
            return false;
        }
        return "pref_top_row_swipe_gesture_enabled".equals(key)
                || "pref_top_row_swipe_zhuyin_enabled".equals(key)
                || "pref_top_row_swipe_english_qwerty_enabled".equals(key)
                || "pref_snippets_scripts_gesture_enabled".equals(key)
                || "pref_snippets_scripts_zhuyin_enabled".equals(key)
                || "pref_snippets_scripts_english_qwerty_enabled".equals(key);
    }

    public static boolean isLegacySlotPreferenceKey(String key) {
        return key != null && key.startsWith("pref_top_row_swipe_slot_");
    }

    public static String canonicalPreferenceKey(String key) {
        if (key == null || isObsoleteSwipePreferenceKey(key) || isLegacySlotPreferenceKey(key)) {
            return null;
        }
        if (key.startsWith(LEGACY_PREF_PREFIX)) {
            return PREF_PREFIX + key.substring(LEGACY_PREF_PREFIX.length());
        }
        return key;
    }

    public static String legacyPreferenceKey(String canonicalKey) {
        if (canonicalKey != null && canonicalKey.startsWith(PREF_PREFIX)) {
            return LEGACY_PREF_PREFIX + canonicalKey.substring(PREF_PREFIX.length());
        }
        return null;
    }

    public static String reconstructActionsJsonFromLegacySlots(Map<String, ?> values) {
        return GboardTopRowSwipeSettingsStore.reconstructActionsJsonFromLegacySlots(values);
    }

    public static final String METHOD_GET_TOP_ROW_SWIPE_SETTINGS =
            "get_top_row_swipe_settings";
    public static final String METHOD_GET_SCREEN_CONTEXT =
            "get_screen_context";
    public static final String BUNDLE_KEY_SCREEN_CONTEXT_JSON =
            "screen_context_json";
    public static final String METHOD_SET_TOP_ROW_SWIPE_PANEL_AUTO_CLOSE =
            "set_top_row_swipe_panel_auto_close";
    public static final String METHOD_GET_TOP_ROW_SWIPE_JS_STORAGE =
            "get_top_row_swipe_js_storage";
    public static final String METHOD_SET_TOP_ROW_SWIPE_JS_STORAGE =
            "set_top_row_swipe_js_storage";
    public static final String BUNDLE_KEY_TOP_ROW_SWIPE_ENABLED =
            "top_row_swipe_enabled";
    public static final String BUNDLE_KEY_TOP_ROW_SWIPE_GESTURE_ENABLED =
            "top_row_swipe_gesture_enabled";
    public static final String BUNDLE_KEY_TOP_ROW_SWIPE_TOOLBAR_PANEL_ENABLED =
            "top_row_swipe_toolbar_panel_enabled";
    public static final String BUNDLE_KEY_TOP_ROW_SWIPE_PANEL_AUTO_CLOSE =
            "top_row_swipe_panel_auto_close";
    public static final String BUNDLE_KEY_TOP_ROW_SWIPE_PANEL_COLUMNS =
            "top_row_swipe_panel_columns";
    public static final String BUNDLE_KEY_TOP_ROW_SWIPE_GROUPS_JSON =
            "top_row_swipe_groups_json";
    public static final String BUNDLE_KEY_TOP_ROW_SWIPE_ACTIONS_JSON =
            "top_row_swipe_actions_json";
    public static final String BUNDLE_KEY_TOP_ROW_SWIPE_ZHUYIN_ENABLED =
            "top_row_swipe_zhuyin_enabled";
    public static final String BUNDLE_KEY_TOP_ROW_SWIPE_ENGLISH_QWERTY_ENABLED =
            "top_row_swipe_english_qwerty_enabled";
    public static final String BUNDLE_KEY_TOP_ROW_SWIPE_DISPLAY_TEXTS =
            "top_row_swipe_display_texts";
    public static final String BUNDLE_KEY_TOP_ROW_SWIPE_COMMIT_TEXTS =
            "top_row_swipe_commit_texts";
    public static final String BUNDLE_KEY_TOP_ROW_SWIPE_IS_JAVA_SCRIPT =
            "top_row_swipe_is_java_script";
    public static final String BUNDLE_KEY_TOP_ROW_SWIPE_SCRIPT_TEXTS =
            "top_row_swipe_script_texts";
    public static final String BUNDLE_KEY_TOP_ROW_SWIPE_TIMEOUTS_MS =
            "top_row_swipe_timeouts_ms";
    public static final String BUNDLE_KEY_TOP_ROW_SWIPE_GLOBAL_JAVA_SCRIPT =
            "top_row_swipe_global_java_script";
    public static final String BUNDLE_KEY_TOP_ROW_SWIPE_JS_RESPONSE_BODY_LIMIT_BYTES =
            "top_row_swipe_js_response_body_limit_bytes";
    public static final String BUNDLE_KEY_TOP_ROW_SWIPE_JS_TIMEOUT_MAX_MS =
            "top_row_swipe_js_timeout_max_ms";
    public static final String BUNDLE_KEY_TOP_ROW_SWIPE_JS_MEMORY_LIMIT_BYTES =
            "top_row_swipe_js_memory_limit_bytes";
    public static final String BUNDLE_KEY_TOP_ROW_SWIPE_JS_MAX_STACK_BYTES =
            "top_row_swipe_js_max_stack_bytes";
    public static final String BUNDLE_KEY_TOP_ROW_SWIPE_JS_STORAGE_LIMIT_BYTES =
            "top_row_swipe_js_storage_limit_bytes";
    public static final String BUNDLE_KEY_TOP_ROW_SWIPE_JS_STORAGE_JSON =
            "top_row_swipe_js_storage_json";

    protected GboardTopRowSwipeSettings() {
    }

    public static final class ActionGroup {
        public final String id;
        public final String name;

        // Zero inherits the current panel setting and is omitted from JSON.
        public final int columns;

        public ActionGroup(String id, String name) {
            this(id, name, 0);
        }

        public ActionGroup(String id, String name, int columns) {
            this.columns = columns >= MIN_PANEL_COLUMNS && columns <= MAX_PANEL_COLUMNS
                    ? columns : 0;
            this.id = id != null && !id.trim().isEmpty() ? id.trim() : DEFAULT_GROUP_ID;
            this.name = name != null ? name.trim() : "";
        }
    }

    public static final class SlotText {
        public final String id;
        public final String groupId;
        public final String displayText;
        public final String commitText;
        public final boolean isJavaScript;
        public final String scriptText;
        public final int timeoutMs;
        public final boolean autoUseAllInput;
        public final boolean showInToolbar;
        public final String toolbarIcon;
        public final String toolbarLabel;

        public SlotText(String displayText, String commitText) {
            this("", DEFAULT_GROUP_ID, displayText, commitText, false, "", DEFAULT_TIMEOUT_MS,
                    false, false, GboardSnippetToolbarIcons.ICON_AUTO, "");
        }

        public SlotText(String displayText, String commitText, boolean isJavaScript,
                String scriptText, int timeoutMs) {
            this("", DEFAULT_GROUP_ID, displayText, commitText, isJavaScript, scriptText,
                    timeoutMs, false, false, GboardSnippetToolbarIcons.ICON_AUTO, "");
        }

        public SlotText(String displayText, String commitText, boolean isJavaScript,
                String scriptText, int timeoutMs, boolean autoUseAllInput) {
            this("", DEFAULT_GROUP_ID, displayText, commitText, isJavaScript, scriptText,
                    timeoutMs, autoUseAllInput, false, GboardSnippetToolbarIcons.ICON_AUTO, "");
        }

        public SlotText(String id, String groupId, String displayText, String commitText,
                boolean isJavaScript, String scriptText, int timeoutMs) {
            this(id, groupId, displayText, commitText, isJavaScript, scriptText, timeoutMs,
                    false, false, GboardSnippetToolbarIcons.ICON_AUTO, "");
        }

        public SlotText(String id, String groupId, String displayText, String commitText,
                boolean isJavaScript, String scriptText, int timeoutMs, boolean autoUseAllInput) {
            this(id, groupId, displayText, commitText, isJavaScript, scriptText, timeoutMs,
                    autoUseAllInput, false, GboardSnippetToolbarIcons.ICON_AUTO, "");
        }

        public SlotText(String id, String groupId, String displayText, String commitText,
                boolean isJavaScript, String scriptText, int timeoutMs, boolean autoUseAllInput,
                boolean showInToolbar, String toolbarIcon, String toolbarLabel) {
            this.id = id != null ? id.trim() : "";
            this.groupId = groupId != null && !groupId.trim().isEmpty()
                    ? groupId.trim() : DEFAULT_GROUP_ID;
            this.displayText = displayText;
            this.commitText = commitText;
            this.isJavaScript = isJavaScript;
            this.scriptText = scriptText;
            this.timeoutMs = timeoutMs;
            this.autoUseAllInput = isJavaScript && autoUseAllInput;
            this.showInToolbar = showInToolbar;
            this.toolbarIcon = GboardSnippetToolbarIcons.sanitizeIconPreset(toolbarIcon);
            this.toolbarLabel = GboardSnippetToolbarIcons.sanitizeCustomBadgeLabel(toolbarLabel);
        }

        public SlotText withGroupId(String newGroupId) {
            return new SlotText(id, newGroupId, displayText, commitText,
                    isJavaScript, scriptText, timeoutMs, autoUseAllInput,
                    showInToolbar, toolbarIcon, toolbarLabel);
        }

        public SlotText withId(String newId) {
            return new SlotText(newId, groupId, displayText, commitText,
                    isJavaScript, scriptText, timeoutMs, autoUseAllInput,
                    showInToolbar, toolbarIcon, toolbarLabel);
        }
    }

    public static final class RuntimeSettings {
        public final boolean available;
        public final boolean enabled;
        public final boolean swipeGestureEnabled;
        public final boolean toolbarPanelEnabled;
        public final boolean panelAutoClose;
        public final int panelColumns;
        public final boolean zhuyinEnabled;
        public final boolean englishQwertyEnabled;
        public final boolean debugErrors;
        public final String globalJavaScript;
        public final JavaScriptRuntimeLimits javaScriptRuntimeLimits;
        public final List<ActionGroup> groups;
        public final List<SlotText> slots;
        public final List<SlotText> actions;

        RuntimeSettings(boolean available, boolean enabled, boolean zhuyinEnabled,
                boolean englishQwertyEnabled, String globalJavaScript,
                JavaScriptRuntimeLimits javaScriptRuntimeLimits,
                List<SlotText> slots) {
            this(available, enabled,
                    available && DEFAULT_SWIPE_GESTURE_ENABLED,
                    available && DEFAULT_TOOLBAR_PANEL_ENABLED,
                    available && DEFAULT_PANEL_AUTO_CLOSE,
                    DEFAULT_PANEL_COLUMNS,
                    zhuyinEnabled, englishQwertyEnabled,
                    false, globalJavaScript, javaScriptRuntimeLimits,
                    GboardTopRowSwipeSettingsPreviewData.defaultGroups(),
                    slots,
                    slots);
        }

        RuntimeSettings(boolean available, boolean enabled,
                boolean swipeGestureEnabled, boolean toolbarPanelEnabled,
                boolean panelAutoClose, boolean zhuyinEnabled,
                boolean englishQwertyEnabled, String globalJavaScript,
                JavaScriptRuntimeLimits javaScriptRuntimeLimits,
                List<SlotText> slots) {
            this(available, enabled, swipeGestureEnabled, toolbarPanelEnabled,
                    panelAutoClose, DEFAULT_PANEL_COLUMNS,
                    zhuyinEnabled, englishQwertyEnabled,
                    false, globalJavaScript, javaScriptRuntimeLimits,
                    GboardTopRowSwipeSettingsPreviewData.defaultGroups(),
                    slots,
                    slots);
        }

        RuntimeSettings(boolean available, boolean enabled,
                boolean swipeGestureEnabled, boolean toolbarPanelEnabled,
                boolean panelAutoClose, int panelColumns,
                boolean zhuyinEnabled, boolean englishQwertyEnabled,
                boolean debugErrors, String globalJavaScript,
                JavaScriptRuntimeLimits javaScriptRuntimeLimits,
                List<ActionGroup> groups,
                List<SlotText> slots,
                List<SlotText> actions) {
            this.available = available;
            this.enabled = enabled;
            this.swipeGestureEnabled = swipeGestureEnabled;
            this.toolbarPanelEnabled = toolbarPanelEnabled;
            this.panelAutoClose = panelAutoClose;
            this.panelColumns = GboardTopRowSwipeSettingsPreviewData
                    .sanitizePanelColumns(panelColumns);
            this.zhuyinEnabled = zhuyinEnabled;
            this.englishQwertyEnabled = englishQwertyEnabled;
            this.debugErrors = debugErrors;
            this.globalJavaScript = globalJavaScript;
            this.javaScriptRuntimeLimits = javaScriptRuntimeLimits;
            this.groups = groups != null ? groups : Collections.emptyList();
            this.slots = slots != null ? slots : Collections.emptyList();
            this.actions = actions != null ? actions : this.slots;
        }
    }

    public static final class JavaScriptRuntimeLimits {
        public final int responseBodyLimitBytes;
        public final int timeoutMaxMs;
        public final int memoryLimitBytes;
        public final int maxStackBytes;
        public final int storageLimitBytes;

        public JavaScriptRuntimeLimits(int responseBodyLimitBytes, int timeoutMaxMs,
                int memoryLimitBytes, int maxStackBytes) {
            this(responseBodyLimitBytes, timeoutMaxMs, memoryLimitBytes, maxStackBytes,
                    DEFAULT_STORAGE_LIMIT_BYTES);
        }

        public JavaScriptRuntimeLimits(int responseBodyLimitBytes, int timeoutMaxMs,
                int memoryLimitBytes, int maxStackBytes, int storageLimitBytes) {
            this.responseBodyLimitBytes = responseBodyLimitBytes;
            this.timeoutMaxMs = timeoutMaxMs;
            this.memoryLimitBytes = memoryLimitBytes;
            this.maxStackBytes = maxStackBytes;
            this.storageLimitBytes = storageLimitBytes;
        }
    }

    public static final class ExportedSettings {
        final QuickJsGlobals globals;
        public final String globalJavaScript;
        public final JavaScriptRuntimeLimits javaScriptRuntimeLimits;
        public final List<SlotText> slots;
        public final List<ActionGroup> groups;
        public final int panelColumns;

        ExportedSettings(QuickJsGlobals globals,
                JavaScriptRuntimeLimits javaScriptRuntimeLimits,
                List<SlotText> slots,
                List<ActionGroup> groups,
                int panelColumns) {
            this.globals = globals;
            this.globalJavaScript = globals.source;
            this.javaScriptRuntimeLimits = javaScriptRuntimeLimits != null
                    ? javaScriptRuntimeLimits : defaultJavaScriptRuntimeLimits();
            this.slots = slots != null ? slots : Collections.emptyList();
            this.groups = groups != null && !groups.isEmpty()
                    ? groups : GboardTopRowSwipeSettingsPreviewData.defaultGroups();
            this.panelColumns = GboardTopRowSwipeSettingsPreviewData
                    .sanitizePanelColumns(panelColumns);
        }
    }

    public static SharedPreferences preferences(Context context) {
        return GboardTopRowSwipeSettingsStore.preferences(context);
    }

    public static void ensureDefaults(Context context) {
        GboardTopRowSwipeSettingsStore.ensureDefaults(context);
    }

    public static void ensureDefaults(SharedPreferences preferences) {
        GboardTopRowSwipeSettingsStore.ensureDefaults(preferences);
    }

    public static boolean readEnabled(Context context) {
        return GboardTopRowSwipeSettingsStore.readEnabled(context);
    }

    public static boolean readEnabled(SharedPreferences preferences) {
        return GboardTopRowSwipeSettingsStore.readEnabled(preferences);
    }

    public static boolean readSwipeGestureEnabled(Context context) {
        return GboardTopRowSwipeSettingsStore.readSwipeGestureEnabled(context);
    }

    public static boolean readSwipeGestureEnabled(SharedPreferences preferences) {
        return GboardTopRowSwipeSettingsStore.readSwipeGestureEnabled(preferences);
    }

    public static boolean readToolbarPanelEnabled(Context context) {
        return GboardTopRowSwipeSettingsStore.readToolbarPanelEnabled(context);
    }

    public static boolean readToolbarPanelEnabled(SharedPreferences preferences) {
        return GboardTopRowSwipeSettingsStore.readToolbarPanelEnabled(preferences);
    }

    public static boolean readDebugErrors(Context context) {
        return GboardTopRowSwipeSettingsStore.readDebugErrors(context);
    }

    public static boolean readPanelAutoClose(Context context) {
        return GboardTopRowSwipeSettingsStore.readPanelAutoClose(context);
    }

    public static boolean readPanelAutoClose(SharedPreferences preferences) {
        return GboardTopRowSwipeSettingsStore.readPanelAutoClose(preferences);
    }

    public static int readPanelColumns(Context context) {
        return GboardTopRowSwipeSettingsStore.readPanelColumns(context);
    }

    public static int readPanelColumns(SharedPreferences preferences) {
        return GboardTopRowSwipeSettingsStore.readPanelColumns(preferences);
    }

    public static List<ActionGroup> readGroups(Context context) {
        return GboardTopRowSwipeSettingsStore.readGroups(context);
    }

    public static List<ActionGroup> readGroups(SharedPreferences preferences) {
        return GboardTopRowSwipeSettingsStore.readGroups(preferences);
    }

    public static List<SlotText> readActions(Context context) {
        return GboardTopRowSwipeSettingsStore.readActions(context);
    }

    public static List<SlotText> readActions(SharedPreferences preferences) {
        return GboardTopRowSwipeSettingsStore.readActions(preferences);
    }

    public static String readJavaScriptStorageJson(Context context) {
        return GboardTopRowSwipeSettingsStore.readJavaScriptStorageJson(context);
    }

    public static String readJavaScriptStorageJson(SharedPreferences preferences) {
        return GboardTopRowSwipeSettingsStore.readJavaScriptStorageJson(preferences);
    }

    public static boolean readZhuyinEnabled(Context context) {
        return GboardTopRowSwipeSettingsStore.readZhuyinEnabled(context);
    }

    public static boolean readZhuyinEnabled(SharedPreferences preferences) {
        return GboardTopRowSwipeSettingsStore.readZhuyinEnabled(preferences);
    }

    public static boolean readEnglishQwertyEnabled(Context context) {
        return GboardTopRowSwipeSettingsStore.readEnglishQwertyEnabled(context);
    }

    public static boolean readEnglishQwertyEnabled(SharedPreferences preferences) {
        return GboardTopRowSwipeSettingsStore.readEnglishQwertyEnabled(preferences);
    }

    public static String readScreenContext(Context context) {
        if (context == null) {
            return "{}";
        }
        // Try HTTP Server first (reaches Extension process)
        try {
            String json = GboardHttpFetcher.fetch("/context");
            if (json != null && !json.isEmpty() && !json.equals("{}")) {
                return json;
            }
        } catch (Throwable ignored) {
        }
        
        // Fallback to ContentProvider (might be local to Gboard)
        try {
            android.os.Bundle result = context.getContentResolver().call(
                    android.net.Uri.parse("content://dev.jason.gboardpatches.extension.gboard_patches"),
                    METHOD_GET_SCREEN_CONTEXT,
                    null,
                    null);
            if (result != null && result.containsKey(BUNDLE_KEY_SCREEN_CONTEXT_JSON)) {
                String json = result.getString(BUNDLE_KEY_SCREEN_CONTEXT_JSON);
                if (json != null && !json.isEmpty()) {
                    return json;
                }
            }
        } catch (Throwable ignored) {
        }
        return "{}";
    }

    public static String readGlobalJavaScript(Context context) {
        String baseGlobal = GboardTopRowSwipeSettingsStore.readGlobalJavaScript(context);
        String screenContext = readScreenContext(context);
        return "const context = " + screenContext + ";\n" + (baseGlobal != null ? baseGlobal : "");
    }

    public static String readGlobalJavaScript(SharedPreferences preferences) {
        return GboardTopRowSwipeSettingsStore.readGlobalJavaScript(preferences);
    }

    public static JavaScriptRuntimeLimits readJavaScriptRuntimeLimits(Context context) {
        return GboardTopRowSwipeSettingsStore.readJavaScriptRuntimeLimits(context);
    }

    public static JavaScriptRuntimeLimits readJavaScriptRuntimeLimits(
            SharedPreferences preferences) {
        return GboardTopRowSwipeSettingsStore.readJavaScriptRuntimeLimits(preferences);
    }

    public static void writeEnabled(Context context, boolean enabled) {
        GboardTopRowSwipeSettingsStore.writeEnabled(context, enabled);
    }

    public static void writeEnabled(SharedPreferences preferences, boolean enabled) {
        GboardTopRowSwipeSettingsStore.writeEnabled(preferences, enabled);
    }

    public static void writeSwipeGestureEnabled(Context context, boolean enabled) {
        GboardTopRowSwipeSettingsStore.writeSwipeGestureEnabled(context, enabled);
    }

    public static void writeSwipeGestureEnabled(SharedPreferences preferences, boolean enabled) {
        GboardTopRowSwipeSettingsStore.writeSwipeGestureEnabled(preferences, enabled);
    }

    public static void writeToolbarPanelEnabled(Context context, boolean enabled) {
        GboardTopRowSwipeSettingsStore.writeToolbarPanelEnabled(context, enabled);
    }

    public static void writeToolbarPanelEnabled(SharedPreferences preferences, boolean enabled) {
        GboardTopRowSwipeSettingsStore.writeToolbarPanelEnabled(preferences, enabled);
    }

    public static void writePanelAutoClose(Context context, boolean enabled) {
        GboardTopRowSwipeSettingsStore.writePanelAutoClose(context, enabled);
    }

    public static void writePanelAutoClose(SharedPreferences preferences, boolean enabled) {
        GboardTopRowSwipeSettingsStore.writePanelAutoClose(preferences, enabled);
    }

    public static void writePanelColumns(Context context, int columns) {
        GboardTopRowSwipeSettingsStore.writePanelColumns(context, columns);
    }

    public static void writePanelColumns(SharedPreferences preferences, int columns) {
        GboardTopRowSwipeSettingsStore.writePanelColumns(preferences, columns);
    }

    public static void writeGroups(Context context, List<ActionGroup> groups) {
        GboardTopRowSwipeSettingsStore.writeGroups(context, groups);
    }

    public static void writeGroups(SharedPreferences preferences, List<ActionGroup> groups) {
        GboardTopRowSwipeSettingsStore.writeGroups(preferences, groups);
    }

    public static void writeActions(Context context, List<SlotText> actions) {
        GboardTopRowSwipeSettingsStore.writeActions(context, actions);
    }

    public static void writeActions(SharedPreferences preferences, List<SlotText> actions) {
        GboardTopRowSwipeSettingsStore.writeActions(preferences, actions);
    }

    public static void writeJavaScriptStorageJson(Context context, String json) {
        GboardTopRowSwipeSettingsStore.writeJavaScriptStorageJson(context, json);
    }

    public static void writeJavaScriptStorageJson(SharedPreferences preferences, String json) {
        GboardTopRowSwipeSettingsStore.writeJavaScriptStorageJson(preferences, json);
    }

    public static void clearJavaScriptStorage(Context context) {
        GboardTopRowSwipeSettingsStore.clearJavaScriptStorage(context);
    }

    public static void clearJavaScriptStorage(SharedPreferences preferences) {
        GboardTopRowSwipeSettingsStore.clearJavaScriptStorage(preferences);
    }

    public static void writeZhuyinEnabled(Context context, boolean enabled) {
        GboardTopRowSwipeSettingsStore.writeZhuyinEnabled(context, enabled);
    }

    public static void writeZhuyinEnabled(SharedPreferences preferences, boolean enabled) {
        GboardTopRowSwipeSettingsStore.writeZhuyinEnabled(preferences, enabled);
    }

    public static void writeEnglishQwertyEnabled(Context context, boolean enabled) {
        GboardTopRowSwipeSettingsStore.writeEnglishQwertyEnabled(context, enabled);
    }

    public static void writeEnglishQwertyEnabled(SharedPreferences preferences,
            boolean enabled) {
        GboardTopRowSwipeSettingsStore.writeEnglishQwertyEnabled(preferences, enabled);
    }

    public static void writeGlobalJavaScript(Context context, String globalJavaScript) {
        GboardTopRowSwipeSettingsStore.writeGlobalJavaScript(context, globalJavaScript);
    }

    public static void writeGlobalJavaScript(SharedPreferences preferences,
            String globalJavaScript) {
        GboardTopRowSwipeSettingsStore.writeGlobalJavaScript(preferences, globalJavaScript);
    }

    public static void writeJavaScriptRuntimeLimits(Context context,
            JavaScriptRuntimeLimits javaScriptRuntimeLimits) {
        GboardTopRowSwipeSettingsStore.writeJavaScriptRuntimeLimits(
                context,
                javaScriptRuntimeLimits);
    }

    public static void writeJavaScriptRuntimeLimits(SharedPreferences preferences,
            JavaScriptRuntimeLimits javaScriptRuntimeLimits) {
        GboardTopRowSwipeSettingsStore.writeJavaScriptRuntimeLimits(
                preferences,
                javaScriptRuntimeLimits);
    }

    public static List<SlotText> readSlots(Context context) {
        return GboardTopRowSwipeSettingsStore.readSlots(context);
    }

    public static List<SlotText> readSlots(SharedPreferences preferences) {
        return GboardTopRowSwipeSettingsStore.readSlots(preferences);
    }

    public static RuntimeSettings readStrictRuntimeSettings(Context context) {
        return GboardTopRowSwipeSettingsStore.readStrictRuntimeSettings(context);
    }

    public static RuntimeSettings readStrictRuntimeSettings(SharedPreferences preferences) {
        return GboardTopRowSwipeSettingsStore.readStrictRuntimeSettings(preferences);
    }

    public static RuntimeSettings strictRuntimeSettingsFromValues(Map<String, ?> values) {
        return GboardTopRowSwipeSettingsStore.strictRuntimeSettingsFromValues(values);
    }

    public static void writeSlot(Context context, int index, SlotText slot) {
        GboardTopRowSwipeSettingsStore.writeSlot(context, index, slot);
    }

    public static void writeSlot(SharedPreferences preferences, int index, SlotText slot) {
        GboardTopRowSwipeSettingsStore.writeSlot(preferences, index, slot);
    }

    public static void writeSlots(Context context, List<SlotText> slots) {
        GboardTopRowSwipeSettingsStore.writeSlots(context, slots);
    }

    public static void writeSlots(SharedPreferences preferences, List<SlotText> slots) {
        GboardTopRowSwipeSettingsStore.writeSlots(preferences, slots);
    }

    static void writeImportedSettings(SharedPreferences preferences,
            ExportedSettings importedSettings) {
        GboardTopRowSwipeSettingsImportExport.writeImportedSettings(preferences, importedSettings);
    }

    static void writeImportedSettings(Context context, ExportedSettings importedSettings) {
        GboardTopRowSwipeSettingsImportExport.writeImportedSettings(context, importedSettings);
    }

    public static void resetSlot(Context context, int index) {
        GboardTopRowSwipeSettingsStore.resetSlot(context, index);
    }

    public static void resetSlot(SharedPreferences preferences, int index) {
        GboardTopRowSwipeSettingsStore.resetSlot(preferences, index);
    }

    public static void resetGroupSlots(Context context, String groupId) {
        GboardTopRowSwipeSettingsStore.resetGroupSlots(context, groupId);
    }

    public static void resetGroupSlots(SharedPreferences preferences, String groupId) {
        GboardTopRowSwipeSettingsStore.resetGroupSlots(preferences, groupId);
    }

    public static void resetSlots(Context context) {
        GboardTopRowSwipeSettingsStore.resetSlots(context);
    }

    public static void resetSlots(SharedPreferences preferences) {
        GboardTopRowSwipeSettingsStore.resetSlots(preferences);
    }

    public static SlotText defaultSlot(int index) {
        return GboardTopRowSwipeSettingsPreviewData.defaultSlot(index);
    }

    public static List<SlotText> defaultSlots() {
        return GboardTopRowSwipeSettingsPreviewData.defaultSlots();
    }

    public static void initializeRemoteSync(Context context) {
        GboardTopRowSwipeSettingsStore.initializeRemoteSync(context);
    }

    public static boolean syncLocalMirrorToRemote(Context context) {
        return GboardTopRowSwipeSettingsStore.syncLocalMirrorToRemote(context);
    }

    public static boolean copyToRemotePreferences(SharedPreferences localPreferences,
            SharedPreferences remotePreferences) {
        return GboardTopRowSwipeSettingsStore.copyToRemotePreferences(
                localPreferences,
                remotePreferences);
    }

    public static String exportSlots(List<SlotText> slots) {
        return GboardTopRowSwipeSettingsImportExport.exportSlots(slots);
    }

    public static String exportSettings(String globalJavaScript, List<SlotText> slots) {
        return GboardTopRowSwipeSettingsImportExport.exportSettings(globalJavaScript, slots);
    }

    public static String exportSettings(String globalJavaScript,
            JavaScriptRuntimeLimits javaScriptRuntimeLimits, List<SlotText> slots) {
        return GboardTopRowSwipeSettingsImportExport.exportSettings(
                globalJavaScript,
                javaScriptRuntimeLimits,
                slots);
    }

    public static String exportSettings(String globalJavaScript,
            JavaScriptRuntimeLimits javaScriptRuntimeLimits,
            List<ActionGroup> groups,
            int panelColumns,
            List<SlotText> actions) {
        return GboardTopRowSwipeSettingsImportExport.exportSettings(
                globalJavaScript,
                javaScriptRuntimeLimits,
                groups,
                panelColumns,
                actions);
    }

    public static List<ActionGroup> defaultGroups() {
        return GboardTopRowSwipeSettingsPreviewData.defaultGroups();
    }

    public static int sanitizePanelColumns(int columns) {
        return GboardTopRowSwipeSettingsPreviewData.sanitizePanelColumns(columns);
    }

    public static String nextGroupId(List<ActionGroup> existing) {
        return GboardTopRowSwipeSettingsPreviewData.nextGroupId(existing);
    }

    public static String nextActionId(List<SlotText> existing) {
        return GboardTopRowSwipeSettingsPreviewData.nextActionId(existing);
    }

    public static List<SlotText> orderActionsByGroups(
            List<SlotText> actions,
            List<ActionGroup> groups) {
        return GboardTopRowSwipeSettingsPreviewData.orderActionsByGroups(actions, groups);
    }

    public static List<SlotText> reorderActionsByGroupOrders(
            List<SlotText> allActions,
            List<ActionGroup> groups,
            Map<String, List<String>> perGroupOrders) {
        return GboardTopRowSwipeSettingsPreviewData.reorderActionsByGroupOrders(
                allActions, groups, perGroupOrders);
    }

    public static List<SlotText> parseExportedSlots(String text) {
        return GboardTopRowSwipeSettingsImportExport.parseExportedSlots(text);
    }

    public static ExportedSettings parseExportedSettings(String text) {
        return GboardTopRowSwipeSettingsImportExport.parseExportedSettings(text);
    }

    public static List<SlotText> sanitizeSlots(List<String> displays, List<String> commits) {
        return GboardTopRowSwipeSettingsPreviewData.sanitizeSlots(displays, commits);
    }

    public static List<SlotText> sanitizeSlots(List<String> displays, List<String> commits,
            List<Boolean> isJavaScripts, List<String> scripts, List<Integer> timeouts) {
        return GboardTopRowSwipeSettingsPreviewData.sanitizeSlots(
                displays,
                commits,
                isJavaScripts,
                scripts,
                timeouts);
    }

    public static List<SlotText> sanitizeSlots(List<String> displays, List<String> commits,
            List<Boolean> isJavaScripts, List<String> scripts, List<Integer> timeouts,
            int timeoutMaxMs) {
        return GboardTopRowSwipeSettingsPreviewData.sanitizeSlots(
                displays,
                commits,
                isJavaScripts,
                scripts,
                timeouts,
                timeoutMaxMs);
    }

    public static String displayPreferenceKey(int index) {
        return GboardTopRowSwipeSettingsPreviewData.displayPreferenceKey(index);
    }

    public static String commitPreferenceKey(int index) {
        return GboardTopRowSwipeSettingsPreviewData.commitPreferenceKey(index);
    }

    public static String isJavaScriptPreferenceKey(int index) {
        return GboardTopRowSwipeSettingsPreviewData.isJavaScriptPreferenceKey(index);
    }

    public static String scriptPreferenceKey(int index) {
        return GboardTopRowSwipeSettingsPreviewData.scriptPreferenceKey(index);
    }

    public static String timeoutPreferenceKey(int index) {
        return GboardTopRowSwipeSettingsPreviewData.timeoutPreferenceKey(index);
    }

    public static String autoUseAllInputPreferenceKey(int index) {
        return GboardTopRowSwipeSettingsPreviewData.autoUseAllInputPreferenceKey(index);
    }

    public static SlotText resolveEditedSlot(String oldDisplay, String oldCommit,
            String newDisplay, String requestedCommit) {
        return GboardTopRowSwipeSettingsPreviewData.resolveEditedSlot(
                oldDisplay,
                oldCommit,
                newDisplay,
                requestedCommit);
    }

    public static SlotText resolveEditedSlot(String oldDisplay, String oldCommit,
            String newDisplay, String requestedCommit, boolean commitManuallyEdited) {
        return GboardTopRowSwipeSettingsPreviewData.resolveEditedSlot(
                oldDisplay,
                oldCommit,
                newDisplay,
                requestedCommit,
                commitManuallyEdited);
    }

    public static JavaScriptRuntimeLimits defaultJavaScriptRuntimeLimits() {
        return GboardTopRowSwipeSettingsPreviewData.defaultJavaScriptRuntimeLimits();
    }

    public static boolean hasNonEmptyActionsJson(String raw) {
        return GboardTopRowSwipeSettingsStore.hasNonEmptyActionsJson(raw);
    }

    public static JavaScriptRuntimeLimits sanitizeJavaScriptRuntimeLimits(
            JavaScriptRuntimeLimits javaScriptRuntimeLimits) {
        return GboardTopRowSwipeSettingsPreviewData.sanitizeJavaScriptRuntimeLimits(
                javaScriptRuntimeLimits);
    }
}
