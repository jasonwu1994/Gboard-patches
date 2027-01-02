package dev.jason.gboardpatches.extension.toprowswipe;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSettings.ActionGroup;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSettings.ExportedSettings;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSettings.JavaScriptRuntimeLimits;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSettings.SlotText;

final class GboardTopRowSwipeSettingsImportExport {
    private static final String EXPORT_FORMAT_KEY = "format";
    static final String EXPORT_FORMAT_VALUE =
            "gboardpatches.snippets-scripts";
    static final String LEGACY_EXPORT_FORMAT_VALUE =
            "gboardpatches.top-row-swipe.slots";
    private static final String EXPORT_VERSION_KEY = "version";
    static final int EXPORT_VERSION_VALUE = 1;
    static final int LEGACY_EXPORT_VERSION_VALUE = 3;
    private static final String EXPORT_GLOBAL_SCRIPTS_KEY = "globalScripts";
    private static final String EXPORT_GLOBAL_JAVA_SCRIPT_KEY = "globalJavaScript";
    private static final String EXPORT_PANEL_COLUMNS_KEY = "panelColumns";
    private static final String EXPORT_GROUPS_KEY = "groups";
    private static final String EXPORT_GROUP_ID_KEY = "id";
    private static final String EXPORT_GROUP_NAME_KEY = "name";
    private static final String EXPORT_JAVA_SCRIPT_RUNTIME_LIMITS_KEY =
            "javaScriptRuntimeLimits";
    private static final String EXPORT_RESPONSE_BODY_LIMIT_BYTES_KEY =
            "responseBodyLimitBytes";
    private static final String EXPORT_TIMEOUT_MAX_MS_KEY = "timeoutMaxMs";
    private static final String EXPORT_MEMORY_LIMIT_BYTES_KEY = "memoryLimitBytes";
    private static final String EXPORT_MAX_STACK_BYTES_KEY = "maxStackBytes";
    private static final String EXPORT_STORAGE_LIMIT_BYTES_KEY = "storageLimitBytes";
    private static final String EXPORT_ACTIONS_KEY = "actions";
    private static final String LEGACY_EXPORT_SLOTS_KEY = "slots";
    private static final String EXPORT_SLOT_ID_KEY = "id";
    private static final String EXPORT_SLOT_GROUP_ID_KEY = "groupId";
    private static final String EXPORT_DISPLAY_KEY = "displayText";
    private static final String EXPORT_COMMIT_KEY = "commitText";
    private static final String EXPORT_IS_JAVA_SCRIPT_KEY = "isJavaScript";
    private static final String EXPORT_SCRIPT_KEY = "scriptText";
    private static final String EXPORT_TIMEOUT_KEY = "timeoutMs";
    private static final String EXPORT_AUTO_USE_ALL_INPUT_KEY = "autoUseAllInput";
    private static final String EXPORT_SHOW_IN_TOOLBAR_KEY = "showInToolbar";
    private static final String EXPORT_TOOLBAR_ICON_KEY = "toolbarIcon";
    private static final String EXPORT_TOOLBAR_LABEL_KEY = "toolbarLabel";

    private GboardTopRowSwipeSettingsImportExport() {
    }

    static void writeImportedSettings(SharedPreferences preferences,
            ExportedSettings importedSettings) {
        if (preferences == null || importedSettings == null) {
            return;
        }
        prepareImport(preferences, importedSettings).apply();
    }

    static SharedPreferences.Editor prepareImport(SharedPreferences preferences,
            ExportedSettings importedSettings) {
        JavaScriptRuntimeLimits javaScriptRuntimeLimits =
                GboardTopRowSwipeSettingsPreviewData.sanitizeJavaScriptRuntimeLimits(
                        importedSettings.javaScriptRuntimeLimits);
        List<ActionGroup> groups = GboardTopRowSwipeSettingsPreviewData.sanitizeGroups(
                importedSettings.groups);
        List<SlotText> actions = GboardTopRowSwipeSettingsPreviewData.sanitizeDynamicActions(
                importedSettings.slots,
                groups,
                javaScriptRuntimeLimits.timeoutMaxMs);
        SharedPreferences.Editor editor = preferences.edit();
        GboardTopRowSwipeSettingsStore.putGlobals(editor, importedSettings.globals);
        editor.putInt(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_PANEL_COLUMNS,
                GboardTopRowSwipeSettingsPreviewData.sanitizePanelColumns(
                        importedSettings.panelColumns));
        editor.putString(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_GROUPS_JSON,
                GboardTopRowSwipeSettingsPreviewData.serializeGroupsJson(groups));
        editor.putString(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_ACTIONS_JSON,
                GboardTopRowSwipeSettingsPreviewData.serializeActionsJson(
                        actions, groups, javaScriptRuntimeLimits.timeoutMaxMs));
        editor.putInt(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_RESPONSE_BODY_LIMIT_BYTES,
                javaScriptRuntimeLimits.responseBodyLimitBytes);
        editor.putInt(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_TIMEOUT_MAX_MS,
                javaScriptRuntimeLimits.timeoutMaxMs);
        editor.putInt(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_MEMORY_LIMIT_BYTES,
                javaScriptRuntimeLimits.memoryLimitBytes);
        editor.putInt(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_MAX_STACK_BYTES,
                javaScriptRuntimeLimits.maxStackBytes);
        editor.putInt(
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_STORAGE_LIMIT_BYTES,
                javaScriptRuntimeLimits.storageLimitBytes);
        GboardTopRowSwipeSettingsStore.removeLegacyKeys(preferences, editor);
        return editor;
    }

    static void writeImportedSettings(Context context, ExportedSettings importedSettings) {
        if (context == null) {
            return;
        }
        writeImportedSettings(GboardTopRowSwipeSettingsStore.preferences(context), importedSettings);
        GboardTopRowSwipeSettingsStore.scheduleLocalMirrorSync(context);
    }

    static String exportSlots(List<SlotText> slots) {
        return exportSettings(
                "",
                GboardTopRowSwipeSettingsPreviewData.defaultJavaScriptRuntimeLimits(),
                slots);
    }

    static String exportSettings(String globalJavaScript, List<SlotText> slots) {
        return exportSettings(
                globalJavaScript,
                GboardTopRowSwipeSettingsPreviewData.defaultJavaScriptRuntimeLimits(),
                slots);
    }

    static String exportSettings(String globalJavaScript,
            JavaScriptRuntimeLimits javaScriptRuntimeLimits, List<SlotText> slots) {
        return exportSettings(
                globalJavaScript,
                javaScriptRuntimeLimits,
                GboardTopRowSwipeSettingsPreviewData.defaultGroups(),
                GboardTopRowSwipeSettings.DEFAULT_PANEL_COLUMNS,
                slots);
    }

    static String exportSettings(String globalJavaScript,
            JavaScriptRuntimeLimits javaScriptRuntimeLimits,
            List<ActionGroup> groups,
            int panelColumns,
            List<SlotText> slots) {
        return exportLibrary(QuickJsGlobals.legacy(
                globalJavaScript == null || globalJavaScript.isEmpty() ? null : globalJavaScript,
                GboardTopRowSwipeSettingsStore.defaultScriptName(null)),
                javaScriptRuntimeLimits, groups, panelColumns, slots);
    }

    static String exportLibrary(QuickJsGlobals globals,
            JavaScriptRuntimeLimits javaScriptRuntimeLimits, List<ActionGroup> groups,
            int panelColumns, List<SlotText> slots) {
        JavaScriptRuntimeLimits sanitizedRuntimeLimits =
                GboardTopRowSwipeSettingsPreviewData.sanitizeJavaScriptRuntimeLimits(
                        javaScriptRuntimeLimits);
        List<ActionGroup> sanitizedGroups =
                GboardTopRowSwipeSettingsPreviewData.sanitizeGroups(groups);
        int sanitizedColumns = GboardTopRowSwipeSettingsPreviewData
                .sanitizePanelColumns(panelColumns);
        List<SlotText> sanitized = GboardTopRowSwipeSettingsPreviewData.sanitizeDynamicActions(
                slots,
                sanitizedGroups,
                sanitizedRuntimeLimits.timeoutMaxMs);
        StringBuilder builder = new StringBuilder();
        builder.append("{\n");
        builder.append("  \"")
                .append(EXPORT_FORMAT_KEY)
                .append("\": \"")
                .append(escapeJsonString(EXPORT_FORMAT_VALUE))
                .append("\",\n");
        builder.append("  \"")
                .append(EXPORT_VERSION_KEY)
                .append("\": ")
                .append(EXPORT_VERSION_VALUE)
                .append(",\n");
        builder.append("  \"")
                .append(EXPORT_PANEL_COLUMNS_KEY)
                .append("\": ")
                .append(sanitizedColumns)
                .append(",\n");
        builder.append("  \"")
                .append(EXPORT_GLOBAL_SCRIPTS_KEY)
                .append("\": ")
                .append(globals.json(false))
                .append(",\n");
        builder.append("  \"")
                .append(EXPORT_JAVA_SCRIPT_RUNTIME_LIMITS_KEY)
                .append("\": {\n");
        builder.append("    \"")
                .append(EXPORT_RESPONSE_BODY_LIMIT_BYTES_KEY)
                .append("\": ")
                .append(sanitizedRuntimeLimits.responseBodyLimitBytes)
                .append(",\n");
        builder.append("    \"")
                .append(EXPORT_TIMEOUT_MAX_MS_KEY)
                .append("\": ")
                .append(sanitizedRuntimeLimits.timeoutMaxMs)
                .append(",\n");
        builder.append("    \"")
                .append(EXPORT_MEMORY_LIMIT_BYTES_KEY)
                .append("\": ")
                .append(sanitizedRuntimeLimits.memoryLimitBytes)
                .append(",\n");
        builder.append("    \"")
                .append(EXPORT_MAX_STACK_BYTES_KEY)
                .append("\": ")
                .append(sanitizedRuntimeLimits.maxStackBytes)
                .append(",\n");
        builder.append("    \"")
                .append(EXPORT_STORAGE_LIMIT_BYTES_KEY)
                .append("\": ")
                .append(sanitizedRuntimeLimits.storageLimitBytes)
                .append("\n");
        builder.append("  },\n");
        builder.append("  \"")
                .append(EXPORT_GROUPS_KEY)
                .append("\": [\n");
        for (int index = 0; index < sanitizedGroups.size(); index++) {
            ActionGroup group = sanitizedGroups.get(index);
            builder.append("    {\"")
                    .append(EXPORT_GROUP_ID_KEY)
                    .append("\": \"")
                    .append(escapeJsonString(group.id))
                    .append("\", \"")
                    .append(EXPORT_GROUP_NAME_KEY)
                    .append("\": \"")
                    .append(escapeJsonString(group.name))
                    .append('"');
            if (group.columns > 0) {
                builder.append(", \"columns\": ").append(group.columns);
            }
            builder.append('}');
            if (index < sanitizedGroups.size() - 1) {
                builder.append(',');
            }
            builder.append('\n');
        }
        builder.append("  ],\n");
        builder.append("  \"")
                .append(EXPORT_ACTIONS_KEY)
                .append("\": [\n");
        for (int index = 0; index < sanitized.size(); index++) {
            SlotText slot = sanitized.get(index);
            builder.append("    {\"")
                    .append(EXPORT_SLOT_ID_KEY)
                    .append("\": \"")
                    .append(escapeJsonString(slot.id))
                    .append("\", \"")
                    .append(EXPORT_SLOT_GROUP_ID_KEY)
                    .append("\": \"")
                    .append(escapeJsonString(slot.groupId))
                    .append("\", \"")
                    .append(EXPORT_DISPLAY_KEY)
                    .append("\": \"")
                    .append(escapeJsonString(slot.displayText))
                    .append("\", \"")
                    .append(EXPORT_COMMIT_KEY)
                    .append("\": \"")
                    .append(escapeJsonString(slot.commitText))
                    .append("\", \"")
                    .append(EXPORT_IS_JAVA_SCRIPT_KEY)
                    .append("\": ")
                    .append(slot.isJavaScript)
                    .append(", \"")
                    .append(EXPORT_SCRIPT_KEY)
                    .append("\": \"")
                    .append(escapeJsonString(slot.scriptText))
                    .append("\", \"")
                    .append(EXPORT_TIMEOUT_KEY)
                    .append("\": ")
                    .append(slot.timeoutMs)
                    .append(", \"")
                    .append(EXPORT_AUTO_USE_ALL_INPUT_KEY)
                    .append("\": ")
                    .append(slot.isJavaScript && slot.autoUseAllInput)
                    .append(", \"")
                    .append(EXPORT_SHOW_IN_TOOLBAR_KEY)
                    .append("\": ")
                    .append(slot.showInToolbar)
                    .append(", \"")
                    .append(EXPORT_TOOLBAR_ICON_KEY)
                    .append("\": \"")
                    .append(escapeJsonString(slot.toolbarIcon))
                    .append("\", \"")
                    .append(EXPORT_TOOLBAR_LABEL_KEY)
                    .append("\": \"")
                    .append(escapeJsonString(slot.toolbarLabel))
                    .append("\"}");
            if (index < sanitized.size() - 1) {
                builder.append(',');
            }
            builder.append('\n');
        }
        builder.append("  ]\n");
        builder.append("}\n");
        return builder.toString();
    }

    static List<SlotText> parseExportedSlots(String text) {
        return parseExportedSettings(text).slots;
    }

    static ExportedSettings parseExportedSettings(String text) {
        return parseExportedSettings(text, GboardTopRowSwipeSettingsStore.defaultScriptName(null));
    }

    static ExportedSettings parseExportedSettings(String text, String defaultName) {
        if (isBlank(text)) {
            throw SnippetImportError.expected("$", "JSON object");
        }

        Object parsed = new JsonParser(text.startsWith("\uFEFF") ? text.substring(1) : text).parse();
        if (!(parsed instanceof Map<?, ?> rawObject)) {
            throw SnippetImportError.type("$", "object", parsed);
        }

        String format = requiredJsonStringField(rawObject, EXPORT_FORMAT_KEY,
                EXPORT_FORMAT_KEY);
        boolean isNewFormat = EXPORT_FORMAT_VALUE.equals(format);
        boolean isLegacyFormat = LEGACY_EXPORT_FORMAT_VALUE.equals(format);
        if (!isNewFormat && !isLegacyFormat) {
            throw SnippetImportError.expected(EXPORT_FORMAT_KEY,
                    EXPORT_FORMAT_VALUE + " / " + LEGACY_EXPORT_FORMAT_VALUE);
        }
        Integer version = requiredJsonIntegerField(rawObject, EXPORT_VERSION_KEY,
                EXPORT_VERSION_KEY);
        int expectedVersion = isNewFormat ? EXPORT_VERSION_VALUE : LEGACY_EXPORT_VERSION_VALUE;
        if (version.intValue() != expectedVersion) {
            throw SnippetImportError.expected(EXPORT_VERSION_KEY, expectedVersion);
        }
        QuickJsGlobals globals = rawObject.containsKey(EXPORT_GLOBAL_SCRIPTS_KEY)
                ? QuickJsGlobals.fromArray(rawObject.get(EXPORT_GLOBAL_SCRIPTS_KEY))
                : QuickJsGlobals.legacy(optionalJsonStringField(rawObject,
                        EXPORT_GLOBAL_JAVA_SCRIPT_KEY, EXPORT_GLOBAL_JAVA_SCRIPT_KEY), defaultName);
        Integer rawPanelColumns = optionalJsonIntegerField(rawObject,
                EXPORT_PANEL_COLUMNS_KEY,
                EXPORT_PANEL_COLUMNS_KEY);
        int panelColumns = GboardTopRowSwipeSettingsPreviewData.sanitizePanelColumns(
                rawPanelColumns != null
                        ? rawPanelColumns.intValue()
                        : GboardTopRowSwipeSettings.DEFAULT_PANEL_COLUMNS);
        List<ActionGroup> groups = parseExportedGroups(rawObject);
        JavaScriptRuntimeLimits javaScriptRuntimeLimits =
                parseExportedJavaScriptRuntimeLimits(rawObject);
        String actionsKey = isNewFormat && (rawObject.containsKey(EXPORT_ACTIONS_KEY)
                || !rawObject.containsKey(LEGACY_EXPORT_SLOTS_KEY))
                ? EXPORT_ACTIONS_KEY : LEGACY_EXPORT_SLOTS_KEY;
        Object rawSlots = rawObject.get(actionsKey);
        if (!rawObject.containsKey(actionsKey)) throw SnippetImportError.expected(actionsKey, "array");
        if (!(rawSlots instanceof List<?> slotObjects)) {
            throw SnippetImportError.type(actionsKey, "array", rawSlots);
        }

        List<SlotText> parsedSlots = new ArrayList<SlotText>(slotObjects.size());
        for (int index = 0; index < slotObjects.size(); index++) {
            String path = actionsKey + "[" + index + "]";
            Object rawSlot = slotObjects.get(index);
            if (!(rawSlot instanceof Map<?, ?> slotObject)) {
                throw SnippetImportError.type(path, "object", rawSlot);
            }
            String id = optionalJsonStringField(slotObject, EXPORT_SLOT_ID_KEY,
                    path + "." + EXPORT_SLOT_ID_KEY);
            String groupId = optionalJsonStringField(slotObject, EXPORT_SLOT_GROUP_ID_KEY,
                    path + "." + EXPORT_SLOT_GROUP_ID_KEY);
            String display = optionalJsonStringField(slotObject, EXPORT_DISPLAY_KEY,
                    path + "." + EXPORT_DISPLAY_KEY);
            String commit = optionalJsonStringField(slotObject, EXPORT_COMMIT_KEY,
                    path + "." + EXPORT_COMMIT_KEY);
            Boolean isJavaScript = optionalJsonBooleanField(slotObject,
                    EXPORT_IS_JAVA_SCRIPT_KEY,
                    path + "." + EXPORT_IS_JAVA_SCRIPT_KEY);
            String script = optionalJsonStringField(slotObject, EXPORT_SCRIPT_KEY,
                    path + "." + EXPORT_SCRIPT_KEY);
            Integer timeout = optionalJsonIntegerField(slotObject, EXPORT_TIMEOUT_KEY,
                    path + "." + EXPORT_TIMEOUT_KEY);
            Boolean autoUseAllInput = optionalJsonBooleanField(slotObject,
                    EXPORT_AUTO_USE_ALL_INPUT_KEY,
                    path + "." + EXPORT_AUTO_USE_ALL_INPUT_KEY);
            Boolean showInToolbar = optionalJsonBooleanField(slotObject,
                    EXPORT_SHOW_IN_TOOLBAR_KEY,
                    path + "." + EXPORT_SHOW_IN_TOOLBAR_KEY);
            String toolbarIcon = optionalJsonStringField(slotObject,
                    EXPORT_TOOLBAR_ICON_KEY,
                    path + "." + EXPORT_TOOLBAR_ICON_KEY);
            String toolbarLabel = optionalJsonStringField(slotObject,
                    EXPORT_TOOLBAR_LABEL_KEY,
                    path + "." + EXPORT_TOOLBAR_LABEL_KEY);
            String safeDisplay = display != null && !display.trim().isEmpty()
                    ? display.trim()
                    : GboardTopRowSwipeSettingsPreviewData.defaultSlot(index).displayText;
            String safeCommit = commit != null && !commit.trim().isEmpty()
                    ? commit.trim()
                    : safeDisplay;
            boolean jsFlag = isJavaScript != null && isJavaScript.booleanValue();
            String safeScript = jsFlag && script != null ? script.trim() : "";
            int safeTimeout = jsFlag && timeout != null
                    ? Math.max(GboardTopRowSwipeSettings.MIN_TIMEOUT_MS,
                            Math.min(timeout.intValue(), javaScriptRuntimeLimits.timeoutMaxMs))
                    : GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MS;
            boolean safeAutoUseAllInput = jsFlag
                    && autoUseAllInput != null && autoUseAllInput.booleanValue();
            boolean safeShowInToolbar = showInToolbar != null && showInToolbar.booleanValue();
            parsedSlots.add(new SlotText(
                    id != null ? id : "",
                    groupId != null ? groupId : GboardTopRowSwipeSettings.DEFAULT_GROUP_ID,
                    safeDisplay,
                    safeCommit,
                    jsFlag,
                    safeScript,
                    safeTimeout,
                    safeAutoUseAllInput,
                    safeShowInToolbar,
                    toolbarIcon != null ? toolbarIcon : GboardSnippetToolbarIcons.ICON_AUTO,
                    toolbarLabel != null ? toolbarLabel : ""));
        }
        return new ExportedSettings(
                globals,
                javaScriptRuntimeLimits,
                GboardTopRowSwipeSettingsPreviewData.sanitizeDynamicActions(
                        parsedSlots, groups, javaScriptRuntimeLimits.timeoutMaxMs),
                groups,
                panelColumns);
    }

    private static List<ActionGroup> parseExportedGroups(Map<?, ?> rawObject) {
        if (rawObject == null || !rawObject.containsKey(EXPORT_GROUPS_KEY)) {
            return GboardTopRowSwipeSettingsPreviewData.defaultGroups();
        }
        Object rawGroups = rawObject.get(EXPORT_GROUPS_KEY);
        if (!(rawGroups instanceof List<?> groupObjects)) {
            throw SnippetImportError.type(EXPORT_GROUPS_KEY, "array", rawGroups);
        }
        List<ActionGroup> groups = new ArrayList<>(groupObjects.size());
        HashSet<String> ids = new HashSet<>();
        for (int index = 0; index < groupObjects.size(); index++) {
            String path = "groups[" + index + "]";
            Object rawGroup = groupObjects.get(index);
            if (!(rawGroup instanceof Map<?, ?> groupObject)) {
                throw SnippetImportError.type(path, "object", rawGroup);
            }
            String id = requiredJsonStringField(groupObject, EXPORT_GROUP_ID_KEY, path + ".id").trim();
            if (id.isEmpty()) throw SnippetImportError.expected(path + ".id", "string (1+)");
            if (!ids.add(id)) throw SnippetImportError.duplicate(path + ".id");
            String name = optionalJsonStringField(groupObject, EXPORT_GROUP_NAME_KEY, path + ".name");
            if (!GboardTopRowSwipeSettings.DEFAULT_GROUP_ID.equals(id)
                    && (name == null || name.trim().isEmpty())) {
                throw SnippetImportError.expected(path + ".name", "string (1+)");
            }
            Integer columns = optionalJsonIntegerField(groupObject, "columns", path + ".columns");
            groups.add(new ActionGroup(id, name, columns != null ? columns : 0));
        }
        return GboardTopRowSwipeSettingsPreviewData.sanitizeGroups(groups);
    }

    private static String requiredJsonStringField(Map<?, ?> object, String key,
            String label) {
        String value = optionalJsonStringField(object, key, label);
        if (value == null) {
            throw SnippetImportError.expected(label, "string");
        }
        return value;
    }

    private static Integer requiredJsonIntegerField(Map<?, ?> object, String key,
            String label) {
        Integer value = optionalJsonIntegerField(object, key, label);
        if (value == null) {
            throw SnippetImportError.expected(label, "integer");
        }
        return value;
    }

    private static JavaScriptRuntimeLimits parseExportedJavaScriptRuntimeLimits(
            Map<?, ?> rawObject) {
        Object rawRuntimeLimits = rawObject.get(EXPORT_JAVA_SCRIPT_RUNTIME_LIMITS_KEY);
        if (!rawObject.containsKey(EXPORT_JAVA_SCRIPT_RUNTIME_LIMITS_KEY)) {
            return GboardTopRowSwipeSettingsPreviewData.defaultJavaScriptRuntimeLimits();
        }
        if (!(rawRuntimeLimits instanceof Map<?, ?> runtimeLimitsObject)) {
            throw SnippetImportError.type(EXPORT_JAVA_SCRIPT_RUNTIME_LIMITS_KEY, "object", rawRuntimeLimits);
        }
        Integer responseBodyLimitBytes = optionalBudget(runtimeLimitsObject,
                EXPORT_RESPONSE_BODY_LIMIT_BYTES_KEY,
                EXPORT_JAVA_SCRIPT_RUNTIME_LIMITS_KEY + "." + EXPORT_RESPONSE_BODY_LIMIT_BYTES_KEY);
        Integer timeoutMaxMs = optionalBudget(runtimeLimitsObject,
                EXPORT_TIMEOUT_MAX_MS_KEY,
                EXPORT_JAVA_SCRIPT_RUNTIME_LIMITS_KEY + "." + EXPORT_TIMEOUT_MAX_MS_KEY);
        Integer memoryLimitBytes = optionalBudget(runtimeLimitsObject,
                EXPORT_MEMORY_LIMIT_BYTES_KEY,
                EXPORT_JAVA_SCRIPT_RUNTIME_LIMITS_KEY + "." + EXPORT_MEMORY_LIMIT_BYTES_KEY);
        Integer maxStackBytes = optionalBudget(runtimeLimitsObject,
                EXPORT_MAX_STACK_BYTES_KEY,
                EXPORT_JAVA_SCRIPT_RUNTIME_LIMITS_KEY + "." + EXPORT_MAX_STACK_BYTES_KEY);
        Integer storageLimitBytes = optionalBudget(runtimeLimitsObject,
                EXPORT_STORAGE_LIMIT_BYTES_KEY,
                EXPORT_JAVA_SCRIPT_RUNTIME_LIMITS_KEY + "." + EXPORT_STORAGE_LIMIT_BYTES_KEY);
        return GboardTopRowSwipeSettingsPreviewData.sanitizeJavaScriptRuntimeLimits(
                new JavaScriptRuntimeLimits(
                        responseBodyLimitBytes != null
                                ? responseBodyLimitBytes.intValue()
                                : GboardTopRowSwipeSettings.DEFAULT_RESPONSE_BODY_LIMIT_BYTES,
                        timeoutMaxMs != null
                                ? timeoutMaxMs.intValue()
                                : GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MAX_MS,
                        memoryLimitBytes != null
                                ? memoryLimitBytes.intValue()
                                : GboardTopRowSwipeSettings.DEFAULT_MEMORY_LIMIT_BYTES,
                        maxStackBytes != null
                                ? maxStackBytes.intValue()
                                : GboardTopRowSwipeSettings.DEFAULT_MAX_STACK_BYTES,
                        storageLimitBytes != null
                                ? storageLimitBytes.intValue()
                                : GboardTopRowSwipeSettings.DEFAULT_STORAGE_LIMIT_BYTES));
    }

    private static String optionalJsonStringField(Map<?, ?> object, String key,
            String label) {
        if (object == null || !object.containsKey(key)) {
            return null;
        }
        Object value = object.get(key);
        if (value instanceof String stringValue) {
            return stringValue;
        }
        throw SnippetImportError.type(label, "string", value);
    }

    private static Boolean optionalJsonBooleanField(Map<?, ?> object, String key,
            String label) {
        if (object == null || !object.containsKey(key)) {
            return null;
        }
        Object value = object.get(key);
        if (value instanceof Boolean booleanValue) {
            return booleanValue;
        }
        throw SnippetImportError.type(label, "boolean", value);
    }

    private static Integer optionalBudget(Map<?, ?> object, String key, String path) {
        Object value = object.get(key);
        if (value instanceof Number number && (number.longValue() < 1
                || number.longValue() > Integer.MAX_VALUE)) {
            throw SnippetImportError.expected(path, "1–" + Integer.MAX_VALUE);
        }
        return optionalJsonIntegerField(object, key, path);
    }

    private static Integer optionalJsonIntegerField(Map<?, ?> object, String key,
            String label) {
        if (object == null || !object.containsKey(key)) {
            return null;
        }
        Object value = object.get(key);
        if (value instanceof Long longValue) {
            long rawValue = longValue.longValue();
            if (rawValue >= Integer.MIN_VALUE && rawValue <= Integer.MAX_VALUE) {
                return Integer.valueOf((int) rawValue);
            }
        } else if (value instanceof Integer intValue) {
            return intValue;
        }
        throw SnippetImportError.type(label, "integer", value);
    }

    private static String escapeJsonString(String value) {
        String rawValue = value != null ? value : "";
        StringBuilder builder = new StringBuilder(rawValue.length());
        for (int index = 0; index < rawValue.length(); index++) {
            char character = rawValue.charAt(index);
            switch (character) {
                case '"':
                    builder.append("\\\"");
                    break;
                case '\\':
                    builder.append("\\\\");
                    break;
                case '\b':
                    builder.append("\\b");
                    break;
                case '\f':
                    builder.append("\\f");
                    break;
                case '\n':
                    builder.append("\\n");
                    break;
                case '\r':
                    builder.append("\\r");
                    break;
                case '\t':
                    builder.append("\\t");
                    break;
                default:
                    if (character < 0x20 || character == '\u2028'
                            || character == '\u2029') {
                        builder.append("\\u");
                        String hex = Integer.toHexString(character);
                        for (int pad = hex.length(); pad < 4; pad++) {
                            builder.append('0');
                        }
                        builder.append(hex);
                    } else {
                        builder.append(character);
                    }
                    break;
            }
        }
        return builder.toString();
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static final class JsonParser {
        private final String text;
        private int position;

        JsonParser(String text) {
            this.text = text != null ? text : "";
        }

        Object parse() {
            Object value = parseValue();
            skipWhitespace();
            if (position != text.length()) {
                throw error("Unexpected trailing JSON content.");
            }
            return value;
        }

        private Object parseValue() {
            skipWhitespace();
            if (position >= text.length()) {
                throw error("Unexpected end of JSON.");
            }
            char character = text.charAt(position);
            if (character == '{') {
                return parseObject();
            }
            if (character == '[') {
                return parseArray();
            }
            if (character == '"') {
                return parseString();
            }
            if (character == '-' || isDigit(character)) {
                return parseNumber();
            }
            if (consumeLiteral("true")) {
                return Boolean.TRUE;
            }
            if (consumeLiteral("false")) {
                return Boolean.FALSE;
            }
            if (consumeLiteral("null")) {
                return null;
            }
            throw error("Unexpected JSON value.");
        }

        private static final int MAX_DEPTH = 64;
        private int depth;

        private Map<String, Object> parseObject() {
            if (++depth > MAX_DEPTH) {
                throw error("JSON nesting depth > " + MAX_DEPTH);
            }
            try {
                expect('{');
                Map<String, Object> object = new HashMap<String, Object>();
                skipWhitespace();
                if (consume('}')) {
                    return object;
                }
                while (true) {
                    skipWhitespace();
                    if (position >= text.length() || text.charAt(position) != '"') {
                        throw error("JSON object keys must be strings.");
                    }
                    String key = parseString();
                    skipWhitespace();
                    expect(':');
                    if (object.containsKey(key)) throw error("Duplicate JSON key.");
                    object.put(key, parseValue());
                    skipWhitespace();
                    if (consume('}')) {
                        return object;
                    }
                    expect(',');
                }
            } finally {
                depth--;
            }
        }

        private List<Object> parseArray() {
            if (++depth > MAX_DEPTH) {
                throw error("JSON nesting depth > " + MAX_DEPTH);
            }
            try {
                expect('[');
                List<Object> array = new ArrayList<Object>();
                skipWhitespace();
                if (consume(']')) {
                    return array;
                }
                while (true) {
                    array.add(parseValue());
                    skipWhitespace();
                    if (consume(']')) {
                        return array;
                    }
                    expect(',');
                }
            } finally {
                depth--;
            }
        }

        private String parseString() {
            expect('"');
            StringBuilder builder = new StringBuilder();
            while (position < text.length()) {
                char character = text.charAt(position++);
                if (character == '"') {
                    return builder.toString();
                }
                if (character != '\\') {
                    if (character < 0x20) {
                        throw error("Unescaped control character in JSON string.");
                    }
                    builder.append(character);
                    continue;
                }
                if (position >= text.length()) {
                    throw error("Unterminated JSON string escape.");
                }
                char escaped = text.charAt(position++);
                switch (escaped) {
                    case '"':
                    case '\\':
                    case '/':
                        builder.append(escaped);
                        break;
                    case 'b':
                        builder.append('\b');
                        break;
                    case 'f':
                        builder.append('\f');
                        break;
                    case 'n':
                        builder.append('\n');
                        break;
                    case 'r':
                        builder.append('\r');
                        break;
                    case 't':
                        builder.append('\t');
                        break;
                    case 'u':
                        builder.append(parseUnicodeEscape());
                        break;
                    default:
                        throw error("Unsupported JSON string escape.");
                }
            }
            throw error("Unterminated JSON string.");
        }

        private char parseUnicodeEscape() {
            if (position + 4 > text.length()) {
                throw error("Incomplete JSON unicode escape.");
            }
            int value = 0;
            for (int offset = 0; offset < 4; offset++) {
                char character = text.charAt(position++);
                int digit = Character.digit(character, 16);
                if (digit < 0) {
                    throw error("Invalid JSON unicode escape.");
                }
                value = (value << 4) + digit;
            }
            return (char) value;
        }

        private Number parseNumber() {
            int start = position;
            consume('-');
            if (consume('0')) {
                // Leading zero is valid only for the single zero digit.
            } else {
                if (position >= text.length() || !isDigit(text.charAt(position))) {
                    throw error("Invalid JSON number.");
                }
                while (position < text.length() && isDigit(text.charAt(position))) {
                    position++;
                }
            }
            boolean floatingPoint = false;
            if (consume('.')) {
                floatingPoint = true;
                if (position >= text.length() || !isDigit(text.charAt(position))) {
                    throw error("Invalid JSON number fraction.");
                }
                while (position < text.length() && isDigit(text.charAt(position))) {
                    position++;
                }
            }
            if (position < text.length()
                    && (text.charAt(position) == 'e' || text.charAt(position) == 'E')) {
                floatingPoint = true;
                position++;
                if (position < text.length()
                        && (text.charAt(position) == '+' || text.charAt(position) == '-')) {
                    position++;
                }
                if (position >= text.length() || !isDigit(text.charAt(position))) {
                    throw error("Invalid JSON number exponent.");
                }
                while (position < text.length() && isDigit(text.charAt(position))) {
                    position++;
                }
            }
            String numberText = text.substring(start, position);
            try {
                if (floatingPoint) {
                    return Double.valueOf(Double.parseDouble(numberText));
                }
                return Long.valueOf(Long.parseLong(numberText));
            } catch (NumberFormatException exception) {
                throw error("Invalid JSON number.");
            }
        }

        private void skipWhitespace() {
            while (position < text.length()) {
                char character = text.charAt(position);
                if (character != ' ' && character != '\n'
                        && character != '\r' && character != '\t') {
                    return;
                }
                position++;
            }
        }

        private boolean consume(char expected) {
            if (position < text.length() && text.charAt(position) == expected) {
                position++;
                return true;
            }
            return false;
        }

        private boolean consumeLiteral(String literal) {
            if (text.startsWith(literal, position)) {
                position += literal.length();
                return true;
            }
            return false;
        }

        private void expect(char expected) {
            if (!consume(expected)) {
                throw error("Expected '" + expected + "'.");
            }
        }

        private IllegalArgumentException error(String message) {
            return SnippetImportError.syntax(text, position, message);
        }

        private static boolean isDigit(char character) {
            return character >= '0' && character <= '9';
        }
    }
}
