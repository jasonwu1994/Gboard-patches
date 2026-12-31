package dev.jason.gboardpatches.extension.toprowswipe;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSettings.ActionGroup;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSettings.JavaScriptRuntimeLimits;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSettings.SlotText;

final class GboardTopRowSwipeSettingsPreviewData {
    private static final List<String> DEFAULT_TEXTS =
            Collections.unmodifiableList(Arrays.asList(
                    "😀",
                    "😁",
                    "😂",
                    "🤣",
                    "😃",
                    "😄",
                    "😅",
                    "😆",
                    "😉",
                    "😊"));

    private GboardTopRowSwipeSettingsPreviewData() {
    }

    static SlotText defaultSlot(int index) {
        List<SlotText> defaults = defaultSlots();
        if (index < 0 || index >= defaults.size()) {
            return defaults.get(0);
        }
        return defaults.get(index);
    }

    static List<SlotText> defaultSlots() {
        List<SlotText> slots = new ArrayList<SlotText>(GboardTopRowSwipeSettings.SLOT_COUNT);
        for (int index = 0; index < DEFAULT_TEXTS.size(); index++) {
            String text = DEFAULT_TEXTS.get(index);
            slots.add(new SlotText(
                    defaultActionId(index),
                    GboardTopRowSwipeSettings.DEFAULT_GROUP_ID,
                    text,
                    text,
                    false,
                    "",
                    GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MS));
        }
        return Collections.unmodifiableList(slots);
    }

    static List<ActionGroup> defaultGroups() {
        return Collections.singletonList(
                new ActionGroup(GboardTopRowSwipeSettings.DEFAULT_GROUP_ID, ""));
    }

    static int sanitizePanelColumns(int columns) {
        if (columns < GboardTopRowSwipeSettings.MIN_PANEL_COLUMNS) {
            return GboardTopRowSwipeSettings.MIN_PANEL_COLUMNS;
        }
        if (columns > GboardTopRowSwipeSettings.MAX_PANEL_COLUMNS) {
            return GboardTopRowSwipeSettings.MAX_PANEL_COLUMNS;
        }
        return columns;
    }

    static List<ActionGroup> sanitizeGroups(List<ActionGroup> rawGroups) {
        List<ActionGroup> sanitized = new ArrayList<ActionGroup>();
        Set<String> seenIds = new LinkedHashSet<String>();
        boolean hasDefault = false;
        if (rawGroups != null) {
            for (ActionGroup group : rawGroups) {
                if (group == null || group.id == null || group.id.trim().isEmpty()) {
                    continue;
                }
                String id = group.id.trim();
                if (!seenIds.add(id)) {
                    continue;
                }
                String name = group.name != null ? group.name.trim() : "";
                if (GboardTopRowSwipeSettings.DEFAULT_GROUP_ID.equals(id)) {
                    hasDefault = true;
                } else if (name.isEmpty()) {
                    continue;
                }
                sanitized.add(new ActionGroup(id, name, group.columns));
                if (sanitized.size() >= GboardTopRowSwipeSettings.MAX_GROUP_COUNT) {
                    break;
                }
            }
        }
        if (!hasDefault) {
            if (sanitized.size() >= GboardTopRowSwipeSettings.MAX_GROUP_COUNT) {
                sanitized.remove(sanitized.size() - 1);
            }
            sanitized.add(0, new ActionGroup(GboardTopRowSwipeSettings.DEFAULT_GROUP_ID, ""));
        }
        return Collections.unmodifiableList(sanitized);
    }

    static String serializeGroupsJson(List<ActionGroup> groups) {
        List<ActionGroup> sanitized = sanitizeGroups(groups);
        StringBuilder builder = new StringBuilder();
        builder.append('[');
        for (int index = 0; index < sanitized.size(); index++) {
            ActionGroup group = sanitized.get(index);
            if (index > 0) {
                builder.append(',');
            }
            builder.append("{\"id\":\"")
                    .append(GboardTopRowSwipeStorage.escapeJson(group.id))
                    .append("\",\"name\":\"")
                    .append(GboardTopRowSwipeStorage.escapeJson(group.name))
                    .append('"');
            if (group.columns > 0) {
                builder.append(",\"columns\":").append(group.columns);
            }
            builder.append('}');
        }
        builder.append(']');
        return builder.toString();
    }

    static List<ActionGroup> parseGroupsJson(String json) {
        if (isBlank(json)) {
            return defaultGroups();
        }
        try {
            Object parsed = new GboardTopRowSwipeStorage.SimpleJsonParser(json).parse();
            if (!(parsed instanceof List<?> rawList)) {
                return defaultGroups();
            }
            List<ActionGroup> groups = new ArrayList<ActionGroup>();
            for (Object item : rawList) {
                if (item instanceof Map<?, ?> map) {
                    Object rawId = map.get("id");
                    Object rawName = map.get("name");
                    if (rawId instanceof String id && !id.trim().isEmpty()) {
                        String name = rawName instanceof String nameStr ? nameStr : "";
                        int columns = map.get("columns") instanceof Long value
                                && value >= GboardTopRowSwipeSettings.MIN_PANEL_COLUMNS
                                && value <= GboardTopRowSwipeSettings.MAX_PANEL_COLUMNS
                                ? value.intValue() : 0;
                        groups.add(new ActionGroup(id, name, columns));
                    }
                }
            }
            return sanitizeGroups(groups);
        } catch (RuntimeException ignored) {
            return defaultGroups();
        }
    }

    static List<SlotText> sanitizeDynamicActions(
            List<SlotText> rawActions,
            List<ActionGroup> validGroups,
            int timeoutMaxMs) {
        int sanitizedTimeoutMaxMs = sanitizeTimeoutMaxMs(Integer.valueOf(timeoutMaxMs));
        Set<String> allowedGroupIds = new HashSet<String>();
        for (ActionGroup group : sanitizeGroups(validGroups)) {
            allowedGroupIds.add(group.id);
        }
        if (rawActions == null || rawActions.isEmpty()) {
            return defaultSlots();
        }
        List<SlotText> sanitized = new ArrayList<SlotText>();
        Set<String> usedIds = new HashSet<String>();
        int autoSeq = 1;
        for (int index = 0; index < rawActions.size()
                && sanitized.size() < GboardTopRowSwipeSettings.MAX_ACTION_COUNT; index++) {
            SlotText raw = rawActions.get(index);
            if (raw == null) {
                continue;
            }
            String display = raw.displayText != null ? raw.displayText.trim() : "";
            if (display.isEmpty()) {
                continue;
            }
            String commit = raw.commitText != null ? raw.commitText.trim() : "";
            if (commit.isEmpty()) {
                commit = display;
            }
            String groupId = raw.groupId != null && allowedGroupIds.contains(raw.groupId.trim())
                    ? raw.groupId.trim()
                    : GboardTopRowSwipeSettings.DEFAULT_GROUP_ID;
            String id = raw.id != null ? raw.id.trim() : "";
            if (id.isEmpty() || !usedIds.add(id)) {
                while (true) {
                    String candidate = "slot_" + (autoSeq < 10 ? "0" + autoSeq : autoSeq);
                    autoSeq++;
                    if (usedIds.add(candidate)) {
                        id = candidate;
                        break;
                    }
                }
            }
            if (!raw.isJavaScript) {
                sanitized.add(new SlotText(id, groupId, display, commit, false, "",
                        GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MS, false,
                        raw.showInToolbar, raw.toolbarIcon, raw.toolbarLabel));
            } else {
                String script = raw.scriptText != null ? raw.scriptText.trim() : "";
                int timeout = sanitizeTimeout(Integer.valueOf(raw.timeoutMs), sanitizedTimeoutMaxMs);
                sanitized.add(new SlotText(id, groupId, display, commit, true, script, timeout,
                        raw.autoUseAllInput,
                        raw.showInToolbar, raw.toolbarIcon, raw.toolbarLabel));
            }
        }
        if (sanitized.isEmpty()) {
            return defaultSlots();
        }
        return orderActionsByGroups(sanitized, sanitizeGroups(validGroups));
    }

    static List<SlotText> orderActionsByGroups(
            List<SlotText> actions,
            List<ActionGroup> groups) {
        if (actions == null || actions.isEmpty()) {
            return Collections.emptyList();
        }
        List<ActionGroup> orderedGroups = sanitizeGroups(groups);
        List<SlotText> ordered = new ArrayList<SlotText>(actions.size());
        Set<String> seenGroups = new LinkedHashSet<String>();
        for (ActionGroup group : orderedGroups) {
            seenGroups.add(group.id);
            for (SlotText action : actions) {
                if (action != null && group.id.equals(action.groupId)) {
                    ordered.add(action);
                }
            }
        }
        for (SlotText action : actions) {
            if (action != null && !seenGroups.contains(action.groupId)) {
                ordered.add(action.withGroupId(GboardTopRowSwipeSettings.DEFAULT_GROUP_ID));
            }
        }
        return Collections.unmodifiableList(ordered);
    }

    static List<SlotText> reorderActionsByGroupOrders(
            List<SlotText> allActions,
            List<ActionGroup> groups,
            Map<String, List<String>> perGroupOrders) {
        List<ActionGroup> orderedGroups = sanitizeGroups(groups);
        List<SlotText> current = allActions != null ? allActions : Collections.emptyList();
        if (perGroupOrders == null || perGroupOrders.isEmpty()) {
            return orderActionsByGroups(current, orderedGroups);
        }
        List<SlotText> result = new ArrayList<SlotText>(current.size());
        for (ActionGroup group : orderedGroups) {
            List<SlotText> groupActions = new ArrayList<SlotText>();
            for (SlotText action : current) {
                if (action != null && group.id.equals(action.groupId)) {
                    groupActions.add(action);
                }
            }
            List<String> requestedOrder = perGroupOrders.get(group.id);
            if (requestedOrder == null || requestedOrder.isEmpty()) {
                result.addAll(groupActions);
                continue;
            }
            Set<String> added = new HashSet<String>();
            for (String id : requestedOrder) {
                for (SlotText action : groupActions) {
                    if (action.id.equals(id) && added.add(action.id)) {
                        result.add(action);
                        break;
                    }
                }
            }
            for (SlotText action : groupActions) {
                if (added.add(action.id)) {
                    result.add(action);
                }
            }
        }
        return result.isEmpty() ? current : Collections.unmodifiableList(result);
    }

    static String serializeActionsJson(List<SlotText> actions, List<ActionGroup> groups,
            int timeoutMaxMs) {
        List<SlotText> sanitized = sanitizeDynamicActions(actions, groups, timeoutMaxMs);
        StringBuilder builder = new StringBuilder();
        builder.append('[');
        for (int index = 0; index < sanitized.size(); index++) {
            SlotText slot = sanitized.get(index);
            if (index > 0) {
                builder.append(',');
            }
            builder.append("{\"id\":\"")
                    .append(GboardTopRowSwipeStorage.escapeJson(slot.id))
                    .append("\",\"groupId\":\"")
                    .append(GboardTopRowSwipeStorage.escapeJson(slot.groupId))
                    .append("\",\"displayText\":\"")
                    .append(GboardTopRowSwipeStorage.escapeJson(slot.displayText))
                    .append("\",\"commitText\":\"")
                    .append(GboardTopRowSwipeStorage.escapeJson(slot.commitText))
                    .append("\",\"isJavaScript\":")
                    .append(slot.isJavaScript)
                    .append(",\"scriptText\":\"")
                    .append(GboardTopRowSwipeStorage.escapeJson(slot.scriptText))
                    .append("\",\"timeoutMs\":")
                    .append(slot.timeoutMs)
                    .append(",\"autoUseAllInput\":")
                    .append(slot.isJavaScript && slot.autoUseAllInput)
                    .append(",\"showInToolbar\":")
                    .append(slot.showInToolbar)
                    .append(",\"toolbarIcon\":\"")
                    .append(GboardTopRowSwipeStorage.escapeJson(slot.toolbarIcon))
                    .append("\",\"toolbarLabel\":\"")
                    .append(GboardTopRowSwipeStorage.escapeJson(slot.toolbarLabel))
                    .append("\"}");
        }
        builder.append(']');
        return builder.toString();
    }

    static List<SlotText> parseActionsJson(String json, List<ActionGroup> validGroups,
            int timeoutMaxMs) {
        if (isBlank(json)) {
            return null;
        }
        try {
            Object parsed = new GboardTopRowSwipeStorage.SimpleJsonParser(json).parse();
            if (!(parsed instanceof List<?> rawList) || rawList.isEmpty()) {
                return null;
            }
            List<SlotText> actions = new ArrayList<SlotText>();
            for (Object item : rawList) {
                if (!(item instanceof Map<?, ?> map)) {
                    continue;
                }
                String id = map.get("id") instanceof String s ? s : "";
                String groupId = map.get("groupId") instanceof String s
                        ? s : GboardTopRowSwipeSettings.DEFAULT_GROUP_ID;
                String display = map.get("displayText") instanceof String s ? s : "";
                String commit = map.get("commitText") instanceof String s ? s : "";
                boolean isJs = map.get("isJavaScript") instanceof Boolean b && b.booleanValue();
                String script = map.get("scriptText") instanceof String s ? s : "";
                int timeout = GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MS;
                Object rawTimeout = map.get("timeoutMs");
                if (rawTimeout instanceof Number number) {
                    timeout = number.intValue();
                }
                boolean autoUseAllInput = isJs
                        && map.get("autoUseAllInput") instanceof Boolean b && b.booleanValue();
                boolean showInToolbar =
                        map.get("showInToolbar") instanceof Boolean b && b.booleanValue();
                String toolbarIcon = map.get("toolbarIcon") instanceof String s
                        ? s : GboardSnippetToolbarIcons.ICON_AUTO;
                String toolbarLabel = map.get("toolbarLabel") instanceof String s ? s : "";
                actions.add(new SlotText(id, groupId, display, commit, isJs, script, timeout,
                        autoUseAllInput, showInToolbar, toolbarIcon, toolbarLabel));
            }
            return actions.isEmpty()
                    ? null
                    : sanitizeDynamicActions(actions, validGroups, timeoutMaxMs);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    static String nextGroupId(List<ActionGroup> existing) {
        Set<String> used = new HashSet<String>();
        if (existing != null) {
            for (ActionGroup group : existing) {
                if (group != null && group.id != null) {
                    used.add(group.id);
                }
            }
        }
        for (int index = 1; index < 10_000; index++) {
            String candidate = "group_" + index;
            if (!used.contains(candidate)) {
                return candidate;
            }
        }
        return "group_" + System.currentTimeMillis();
    }

    static String nextActionId(List<SlotText> existing) {
        Set<String> used = new HashSet<String>();
        if (existing != null) {
            for (SlotText slot : existing) {
                if (slot != null && slot.id != null) {
                    used.add(slot.id);
                }
            }
        }
        for (int attempt = 0; attempt < 32; attempt++) {
            String hex = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
            String candidate = "act_" + hex;
            if (!used.contains(candidate)) {
                return candidate;
            }
        }
        return "act_" + Long.toHexString(System.nanoTime());
    }

    private static String defaultActionId(int index) {
        return "slot_" + paddedOneBasedIndex(index);
    }

    static List<SlotText> sanitizeSlots(List<String> displays, List<String> commits) {
        return sanitizeSlots(displays, commits, null, null, null,
                GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MAX_MS);
    }

    static List<SlotText> sanitizeSlots(List<String> displays, List<String> commits,
            List<Boolean> isJavaScripts, List<String> scripts, List<Integer> timeouts) {
        return sanitizeSlots(displays, commits, isJavaScripts, scripts, timeouts,
                GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MAX_MS);
    }

    static List<SlotText> sanitizeSlots(List<String> displays, List<String> commits,
            List<Boolean> isJavaScripts, List<String> scripts, List<Integer> timeouts,
            int timeoutMaxMs) {
        return sanitizeSlots(displays, commits, isJavaScripts, scripts, timeouts, null,
                timeoutMaxMs);
    }

    static List<SlotText> sanitizeSlots(List<String> displays, List<String> commits,
            List<Boolean> isJavaScripts, List<String> scripts, List<Integer> timeouts,
            List<Boolean> autoUseAllInputs, int timeoutMaxMs) {
        List<SlotText> defaults = defaultSlots();
        List<SlotText> sanitized =
                new ArrayList<SlotText>(GboardTopRowSwipeSettings.SLOT_COUNT);
        int sanitizedTimeoutMaxMs = sanitizeTimeoutMaxMs(Integer.valueOf(timeoutMaxMs));
        for (int index = 0; index < GboardTopRowSwipeSettings.SLOT_COUNT; index++) {
            SlotText defaultSlot = defaults.get(index);
            String display = valueAt(displays, index);
            if (isBlank(display)) {
                display = defaultSlot.displayText;
            } else {
                display = display.trim();
            }

            String commit = valueAt(commits, index);
            if (isBlank(commit)) {
                commit = display;
            } else {
                commit = commit.trim();
            }

            boolean isJavaScript = booleanAt(isJavaScripts, index, false);
            if (!isJavaScript) {
                sanitized.add(new SlotText(display, commit, false, "",
                        GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MS, false));
                continue;
            }

            String script = valueAt(scripts, index);
            script = script != null ? script.trim() : "";
            int timeout = sanitizeTimeout(valueAtInteger(timeouts, index), sanitizedTimeoutMaxMs);
            boolean autoUseAllInput = booleanAt(autoUseAllInputs, index, false);
            sanitized.add(new SlotText(display, commit, true, script, timeout, autoUseAllInput));
        }
        return Collections.unmodifiableList(sanitized);
    }

    static String displayPreferenceKey(int index) {
        return "pref_top_row_swipe_slot_" + paddedOneBasedIndex(index) + "_display";
    }

    static String commitPreferenceKey(int index) {
        return "pref_top_row_swipe_slot_" + paddedOneBasedIndex(index) + "_commit";
    }

    static String isJavaScriptPreferenceKey(int index) {
        return "pref_top_row_swipe_slot_" + paddedOneBasedIndex(index) + "_is_js";
    }

    static String scriptPreferenceKey(int index) {
        return "pref_top_row_swipe_slot_" + paddedOneBasedIndex(index) + "_script";
    }

    static String timeoutPreferenceKey(int index) {
        return "pref_top_row_swipe_slot_" + paddedOneBasedIndex(index) + "_timeout";
    }

    static String autoUseAllInputPreferenceKey(int index) {
        return "pref_top_row_swipe_slot_" + paddedOneBasedIndex(index) + "_auto_all_input";
    }

    static List<SlotText> sanitizeSlotTexts(List<SlotText> slots, int timeoutMaxMs) {
        List<String> displays = new ArrayList<String>(GboardTopRowSwipeSettings.SLOT_COUNT);
        List<String> commits = new ArrayList<String>(GboardTopRowSwipeSettings.SLOT_COUNT);
        List<Boolean> isJavaScripts =
                new ArrayList<Boolean>(GboardTopRowSwipeSettings.SLOT_COUNT);
        List<String> scripts = new ArrayList<String>(GboardTopRowSwipeSettings.SLOT_COUNT);
        List<Integer> timeouts = new ArrayList<Integer>(GboardTopRowSwipeSettings.SLOT_COUNT);
        List<Boolean> autoUseAllInputs =
                new ArrayList<Boolean>(GboardTopRowSwipeSettings.SLOT_COUNT);
        for (int index = 0; index < GboardTopRowSwipeSettings.SLOT_COUNT; index++) {
            SlotText slot = valueAtSlotTexts(slots, index);
            displays.add(slot != null ? slot.displayText : null);
            commits.add(slot != null ? slot.commitText : null);
            isJavaScripts.add(slot != null ? Boolean.valueOf(slot.isJavaScript) : null);
            scripts.add(slot != null ? slot.scriptText : null);
            timeouts.add(slot != null ? Integer.valueOf(slot.timeoutMs) : null);
            autoUseAllInputs.add(slot != null ? Boolean.valueOf(slot.autoUseAllInput) : null);
        }
        return sanitizeSlots(displays, commits, isJavaScripts, scripts, timeouts,
                autoUseAllInputs, timeoutMaxMs);
    }

    static SlotText resolveEditedSlot(String oldDisplay, String oldCommit,
            String newDisplay, String requestedCommit) {
        boolean commitManuallyEdited =
                !safeTrim(oldCommit).equals(safeTrim(oldDisplay));
        return resolveEditedSlot(oldDisplay, oldCommit, newDisplay, requestedCommit,
                commitManuallyEdited);
    }

    static SlotText resolveEditedSlot(String oldDisplay, String oldCommit,
            String newDisplay, String requestedCommit, boolean commitManuallyEdited) {
        String display = isBlank(newDisplay) ? safeTrim(oldDisplay) : newDisplay.trim();
        if (isBlank(display)) {
            display = defaultSlots().get(0).displayText;
        }

        String commit;
        if (isBlank(requestedCommit)) {
            commit = display;
        } else if (!commitManuallyEdited
                && safeTrim(oldCommit).equals(safeTrim(oldDisplay))
                && safeTrim(requestedCommit).equals(safeTrim(oldCommit))) {
            commit = display;
        } else {
            commit = requestedCommit.trim();
        }
        return new SlotText(display, commit);
    }

    static JavaScriptRuntimeLimits defaultJavaScriptRuntimeLimits() {
        return new JavaScriptRuntimeLimits(
                GboardTopRowSwipeSettings.DEFAULT_RESPONSE_BODY_LIMIT_BYTES,
                GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MAX_MS,
                GboardTopRowSwipeSettings.DEFAULT_MEMORY_LIMIT_BYTES,
                GboardTopRowSwipeSettings.DEFAULT_MAX_STACK_BYTES,
                GboardTopRowSwipeSettings.DEFAULT_STORAGE_LIMIT_BYTES);
    }

    static JavaScriptRuntimeLimits sanitizeJavaScriptRuntimeLimits(
            JavaScriptRuntimeLimits javaScriptRuntimeLimits) {
        if (javaScriptRuntimeLimits == null) {
            return defaultJavaScriptRuntimeLimits();
        }
        return new JavaScriptRuntimeLimits(
                sanitizeResponseBodyLimitBytes(
                        Integer.valueOf(javaScriptRuntimeLimits.responseBodyLimitBytes)),
                sanitizeTimeoutMaxMs(Integer.valueOf(javaScriptRuntimeLimits.timeoutMaxMs)),
                sanitizeMemoryLimitBytes(
                        Integer.valueOf(javaScriptRuntimeLimits.memoryLimitBytes)),
                sanitizeMaxStackBytes(Integer.valueOf(javaScriptRuntimeLimits.maxStackBytes)),
                sanitizeStorageLimitBytes(
                        Integer.valueOf(javaScriptRuntimeLimits.storageLimitBytes)));
    }

    static int sanitizeStorageLimitBytes(Integer storageLimitBytes) {
        if (storageLimitBytes == null) {
            return GboardTopRowSwipeSettings.DEFAULT_STORAGE_LIMIT_BYTES;
        }
        return GboardTopRowSwipeStorage.sanitizeLimitBytes(storageLimitBytes.intValue());
    }

    private static String valueAt(List<String> values, int index) {
        if (values == null || index < 0 || index >= values.size()) {
            return null;
        }
        return values.get(index);
    }

    private static Integer valueAtInteger(List<Integer> values, int index) {
        if (values == null || index < 0 || index >= values.size()) {
            return null;
        }
        return values.get(index);
    }

    private static boolean booleanAt(List<Boolean> values, int index, boolean defaultValue) {
        if (values == null || index < 0 || index >= values.size()) {
            return defaultValue;
        }
        Boolean value = values.get(index);
        return value != null ? value.booleanValue() : defaultValue;
    }

    private static int sanitizeTimeout(Integer timeoutMs, int timeoutMaxMs) {
        if (timeoutMs == null) {
            return GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MS;
        }
        int timeout = timeoutMs.intValue();
        if (timeout < GboardTopRowSwipeSettings.MIN_TIMEOUT_MS) {
            return GboardTopRowSwipeSettings.MIN_TIMEOUT_MS;
        }
        if (timeout > timeoutMaxMs) {
            return timeoutMaxMs;
        }
        return timeout;
    }

    private static int sanitizeResponseBodyLimitBytes(Integer limitBytes) {
        if (limitBytes == null) {
            return GboardTopRowSwipeSettings.DEFAULT_RESPONSE_BODY_LIMIT_BYTES;
        }
        int limit = limitBytes.intValue();
        if (limit < GboardTopRowSwipeSettings.MIN_RESPONSE_BODY_LIMIT_BYTES) {
            return GboardTopRowSwipeSettings.MIN_RESPONSE_BODY_LIMIT_BYTES;
        }
        if (limit > GboardTopRowSwipeSettings.MAX_RESPONSE_BODY_LIMIT_BYTES) {
            return GboardTopRowSwipeSettings.MAX_RESPONSE_BODY_LIMIT_BYTES;
        }
        return limit;
    }

    private static int sanitizeTimeoutMaxMs(Integer timeoutMaxMs) {
        if (timeoutMaxMs == null) {
            return GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MAX_MS;
        }
        int timeout = timeoutMaxMs.intValue();
        if (timeout < GboardTopRowSwipeSettings.MIN_TIMEOUT_MAX_MS) {
            return GboardTopRowSwipeSettings.MIN_TIMEOUT_MAX_MS;
        }
        if (timeout > GboardTopRowSwipeSettings.MAX_TIMEOUT_MS) {
            return GboardTopRowSwipeSettings.MAX_TIMEOUT_MS;
        }
        return timeout;
    }

    private static int sanitizeMemoryLimitBytes(Integer memoryLimitBytes) {
        if (memoryLimitBytes == null) {
            return GboardTopRowSwipeSettings.DEFAULT_MEMORY_LIMIT_BYTES;
        }
        int limit = memoryLimitBytes.intValue();
        if (limit < GboardTopRowSwipeSettings.MIN_MEMORY_LIMIT_BYTES) {
            return GboardTopRowSwipeSettings.MIN_MEMORY_LIMIT_BYTES;
        }
        if (limit > GboardTopRowSwipeSettings.MAX_MEMORY_LIMIT_BYTES) {
            return GboardTopRowSwipeSettings.MAX_MEMORY_LIMIT_BYTES;
        }
        return limit;
    }

    private static int sanitizeMaxStackBytes(Integer maxStackBytes) {
        if (maxStackBytes == null) {
            return GboardTopRowSwipeSettings.DEFAULT_MAX_STACK_BYTES;
        }
        int limit = maxStackBytes.intValue();
        if (limit < GboardTopRowSwipeSettings.MIN_MAX_STACK_BYTES) {
            return GboardTopRowSwipeSettings.MIN_MAX_STACK_BYTES;
        }
        if (limit > GboardTopRowSwipeSettings.MAX_MAX_STACK_BYTES) {
            return GboardTopRowSwipeSettings.MAX_MAX_STACK_BYTES;
        }
        return limit;
    }

    private static SlotText valueAtSlotTexts(List<SlotText> values, int index) {
        if (values == null || index < 0 || index >= values.size()) {
            return null;
        }
        return values.get(index);
    }

    private static String paddedOneBasedIndex(int index) {
        int oneBased = index + 1;
        return oneBased < 10 ? "0" + oneBased : Integer.toString(oneBased);
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static String safeTrim(String value) {
        return value == null ? "" : value.trim();
    }
}
