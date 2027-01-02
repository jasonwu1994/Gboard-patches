package dev.jason.gboardpatches.extension.toprowswipe;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.text.InputType;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;
import dev.jason.gboardpatches.extension.toprowswipe.QuickJsGlobals.Script;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;

final class GboardTopRowSwipeSlotActions {
    private static final String TAG = "GboardPatches";
    static final String QUICK_JS_NG_DOCS_URL = "https://quickjs-ng.github.io/quickjs/";
    private static final String EXPORT_FILE_NAME = "gboard-snippets-scripts.json";
    private static final String EXPORT_MIME_TYPE = "application/json";
    private static final String[] IMPORT_MIME_TYPES = {
            "application/json",
            "text/json",
            "text/plain"
    };

    private GboardTopRowSwipeSlotActions() {
    }

    static final class OpenQuickJsDocsAction implements Runnable {
        private final GboardPatchesSettingsContract.FeatureHost host;

        OpenQuickJsDocsAction(GboardPatchesSettingsContract.FeatureHost host) {
            this.host = host;
        }

        @Override
        public void run() {
            if (host == null) {
                return;
            }
            try {
                GboardPatchesSettingsContract.openExternalUrl(host, QUICK_JS_NG_DOCS_URL);
            } catch (Throwable throwable) {
                Log.w(TAG, "Failed to open QuickJS-NG documentation URL", throwable);
            }
        }
    }

    static final class ShowPanelColumnsSelectorAction implements Runnable {
        private static final String CUSTOM_VALUE = "custom";
        private static final int[] PRESETS = { 1, 5 };

        private final GboardPatchesSettingsContract.FeatureHost host;
        private final int currentColumns;
        private final GboardTopRowSwipeStrings strings;

        ShowPanelColumnsSelectorAction(GboardPatchesSettingsContract.FeatureHost host,
                int currentColumns,
                GboardTopRowSwipeStrings strings) {
            this.host = host;
            this.currentColumns = currentColumns;
            this.strings = strings;
        }

        private static boolean isPreset(int columns) {
            for (int preset : PRESETS) {
                if (preset == columns) {
                    return true;
                }
            }
            return false;
        }

        @Override
        public void run() {
            if (host == null || host.getContext() == null) {
                return;
            }
            Context context = host.getContext();
            boolean custom = !isPreset(currentColumns);
            String[] labels = new String[PRESETS.length + 1];
            String[] values = new String[PRESETS.length + 1];
            for (int i = 0; i < PRESETS.length; i++) {
                labels[i] = strings.panelColumnsOption(PRESETS[i]);
                values[i] = Integer.toString(PRESETS[i]);
            }
            labels[PRESETS.length] = custom
                    ? strings.panelColumnsCustom + " ("
                            + strings.panelColumnsOption(currentColumns) + ")"
                    : strings.panelColumnsCustom;
            values[PRESETS.length] = CUSTOM_VALUE;
            try {
                GboardPatchesSettingsContract.showChoiceDialog(
                        host,
                        strings.panelColumnsTitle,
                        labels,
                        values,
                        custom ? CUSTOM_VALUE : Integer.toString(currentColumns),
                        CUSTOM_VALUE,
                        () -> showCustomColumnsDialog(context),
                        selected -> {
                            if (CUSTOM_VALUE.equals(selected)) {
                                return;
                            }
                            try {
                                int col = Integer.parseInt(selected);
                                GboardTopRowSwipeSettings.writePanelColumns(context, col);
                                safeRefresh(host);
                            } catch (NumberFormatException ignored) {
                            }
                        });
            } catch (Throwable throwable) {
                Log.w(TAG, "Failed to show panel columns selector", throwable);
            }
        }

        private void showCustomColumnsDialog(Context context) {
            GboardPatchesSettingsContract.showPositiveIntegerDialog(
                    host,
                    strings.panelColumnsTitle,
                    strings.panelColumnsCustomHint,
                    currentColumns,
                    value -> {
                        if (value < GboardTopRowSwipeSettings.MIN_PANEL_COLUMNS
                                || value > GboardTopRowSwipeSettings.MAX_PANEL_COLUMNS) {
                            throw new IllegalArgumentException(strings.panelColumnsCustomError);
                        }
                        GboardTopRowSwipeSettings.writePanelColumns(context, value);
                        safeRefresh(host);
                    });
        }
    }

    static final class ShowManageGroupsAction implements Runnable {
        private final GboardPatchesSettingsContract.FeatureHost host;
        private final GboardTopRowSwipeStrings strings;

        ShowManageGroupsAction(GboardPatchesSettingsContract.FeatureHost host,
                GboardTopRowSwipeStrings strings) {
            this.host = host;
            this.strings = strings;
        }

        @Override
        public void run() {
            if (host == null || host.getContext() == null) {
                return;
            }
            Context context = host.getContext();
            if (!(context instanceof Activity activity) || activity.isFinishing()) {
                return;
            }
            showManageGroupsDialog(activity, context, host, strings);
        }
    }

    static GboardTopRowSwipeSettings.SlotText draftFor(
            List<GboardTopRowSwipeSettings.SlotText> actions, String groupId,
            QuickJsTemplate template, int timeoutMaxMs) {
        String id = GboardTopRowSwipeSettings.nextActionId(actions);
        if (template == null) {
            return new GboardTopRowSwipeSettings.SlotText(id, groupId, "", "", false, "",
                    GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MS);
        }
        return new GboardTopRowSwipeSettings.SlotText(id, groupId, template.title, template.title,
                true, template.code, Math.min(template.timeoutMs, timeoutMaxMs),
                template.autoInput, false, GboardSnippetToolbarIcons.ICON_AUTO, "");
    }

    static final class ShowAddActionDialogAction implements Runnable {
        private final GboardPatchesSettingsContract.FeatureHost host;
        private final GboardTopRowSwipeStrings strings;
        private final String initialGroupId;

        ShowAddActionDialogAction(GboardPatchesSettingsContract.FeatureHost host,
                GboardTopRowSwipeStrings strings) {
            this(host, strings, GboardTopRowSwipeSettings.DEFAULT_GROUP_ID);
        }

        private final QuickJsTemplate template;

        ShowAddActionDialogAction(GboardPatchesSettingsContract.FeatureHost host,
                GboardTopRowSwipeStrings strings, String initialGroupId) {
            this(host, strings, initialGroupId, null);
        }

        ShowAddActionDialogAction(GboardPatchesSettingsContract.FeatureHost host,
                GboardTopRowSwipeStrings strings, String initialGroupId, QuickJsTemplate template) {
            this.template = template;
            this.host = host;
            this.strings = strings;
            this.initialGroupId = initialGroupId != null && !initialGroupId.trim().isEmpty()
                    ? initialGroupId.trim()
                    : GboardTopRowSwipeSettings.DEFAULT_GROUP_ID;
        }

        @Override
        public void run() {
            if (host == null || host.getContext() == null) {
                return;
            }
            Context context = host.getContext();
            if (!(context instanceof Activity activity) || activity.isFinishing()) {
                return;
            }
            try {
                List<GboardTopRowSwipeSettings.SlotText> current =
                        new ArrayList<GboardTopRowSwipeSettings.SlotText>(
                                GboardTopRowSwipeSettings.readActions(context));
                List<GboardTopRowSwipeSettings.ActionGroup> groups =
                        GboardTopRowSwipeSettings.readGroups(context);
                var draft = draftFor(current, initialGroupId, template,
                        GboardTopRowSwipeSettings.readJavaScriptRuntimeLimits(context).timeoutMaxMs);
                GboardTopRowSwipeSlotEditorDialog.show(
                        activity,
                        current.size(),
                        draft,
                        groups,
                        true,
                        editedSlot -> {
                            List<GboardTopRowSwipeSettings.SlotText> updated =
                                    new ArrayList<GboardTopRowSwipeSettings.SlotText>(
                                            GboardTopRowSwipeSettings.readActions(context));
                            updated.add(editedSlot);
                            GboardTopRowSwipeSettings.writeActions(context, updated);
                            safeRefresh(host);
                        },
                        null);
            } catch (Throwable throwable) {
                Log.w(TAG, "Failed to show add action dialog", throwable);
            }
        }
    }

    static final class ShowReorderActionsDialogAction implements Runnable {
        private final GboardPatchesSettingsContract.FeatureHost host;
        private final GboardTopRowSwipeStrings strings;
        private final String initialGroupId;

        ShowReorderActionsDialogAction(GboardPatchesSettingsContract.FeatureHost host,
                GboardTopRowSwipeStrings strings) {
            this(host, strings, null);
        }

        ShowReorderActionsDialogAction(GboardPatchesSettingsContract.FeatureHost host,
                GboardTopRowSwipeStrings strings,
                String initialGroupId) {
            this.host = host;
            this.strings = strings;
            this.initialGroupId = initialGroupId;
        }

        @Override
        public void run() {
            if (host == null || host.getContext() == null) {
                return;
            }
            Context context = host.getContext();
            if (!(context instanceof Activity activity) || activity.isFinishing()) {
                return;
            }
            try {
                List<GboardTopRowSwipeSettings.SlotText> actions =
                        GboardTopRowSwipeSettings.readActions(context);
                List<GboardTopRowSwipeSettings.ActionGroup> groups =
                        GboardTopRowSwipeSettings.readGroups(context);
                List<GboardTopRowSwipeReorderDialog.GroupSection> sections =
                        new ArrayList<GboardTopRowSwipeReorderDialog.GroupSection>(groups.size());
                for (GboardTopRowSwipeSettings.ActionGroup group : groups) {
                    List<GboardTopRowSwipeReorderDialog.Item> groupItems =
                            new ArrayList<GboardTopRowSwipeReorderDialog.Item>();
                    for (GboardTopRowSwipeSettings.SlotText action : actions) {
                        if (action != null && group.id.equals(action.groupId)) {
                            String subtitle = action.isJavaScript
                                    ? "JavaScript"
                                    : (action.commitText != null
                                            && !action.commitText.equals(action.displayText)
                                                    ? action.commitText
                                                    : "");
                            groupItems.add(new GboardTopRowSwipeReorderDialog.Item(
                                    action.id,
                                    action.displayText,
                                    subtitle));
                        }
                    }
                    sections.add(new GboardTopRowSwipeReorderDialog.GroupSection(
                            group.id,
                            strings.groupDisplayName(group),
                            groupItems));
                }
                GboardTopRowSwipeReorderDialog.showGrouped(
                        activity,
                        strings.reorderActionsTitle,
                        strings.reorderActionsMessage,
                        strings.groupEmptyMessage,
                        strings.saveButton,
                        strings.cancelButton,
                        sections,
                        initialGroupId,
                        reorderedByGroup -> {
                            List<GboardTopRowSwipeSettings.SlotText> reordered =
                                    GboardTopRowSwipeSettings.reorderActionsByGroupOrders(
                                            actions,
                                            groups,
                                            reorderedByGroup);
                            if (!reordered.isEmpty()) {
                                GboardTopRowSwipeSettings.writeActions(context, reordered);
                                safeRefresh(host);
                            }
                        });
            } catch (Throwable throwable) {
                Log.w(TAG, "Failed to show reorder actions dialog", throwable);
            }
        }
    }

    static final class ShowJavaScriptStorageDialogAction implements Runnable {
        private final GboardPatchesSettingsContract.FeatureHost host;
        private final GboardTopRowSwipeStrings strings;

        ShowJavaScriptStorageDialogAction(GboardPatchesSettingsContract.FeatureHost host,
                GboardTopRowSwipeStrings strings) {
            this.host = host;
            this.strings = strings;
        }

        @Override
        public void run() {
            if (host == null || host.getContext() == null) {
                return;
            }
            Context context = host.getContext();
            if (!(context instanceof Activity activity) || activity.isFinishing()) {
                return;
            }
            showJavaScriptStorageDialog(activity, context, host, strings);
        }
    }

    static final class ShowSlotEditorAction implements Runnable {
        private final GboardPatchesSettingsContract.FeatureHost host;
        private final int index;
        private final GboardTopRowSwipeSettings.SlotText slot;

        ShowSlotEditorAction(GboardPatchesSettingsContract.FeatureHost host, int index,
                GboardTopRowSwipeSettings.SlotText slot) {
            this.host = host;
            this.index = index;
            this.slot = slot;
        }

        @Override
        public void run() {
            if (host == null || host.getContext() == null) {
                return;
            }
            Context context = host.getContext();
            if (!(context instanceof Activity activity)) {
                return;
            }
            try {
                List<GboardTopRowSwipeSettings.ActionGroup> groups =
                        GboardTopRowSwipeSettings.readGroups(context);
                GboardTopRowSwipeSlotEditorDialog.show(
                        activity,
                        index,
                        slot,
                        groups,
                        false,
                        editedSlot -> {
                            List<GboardTopRowSwipeSettings.SlotText> updated =
                                    new ArrayList<GboardTopRowSwipeSettings.SlotText>(
                                            GboardTopRowSwipeSettings.readActions(context));
                            int targetIndex = findActionIndex(updated, slot.id, index);
                            if (targetIndex >= 0 && targetIndex < updated.size()) {
                                updated.set(targetIndex, editedSlot);
                                GboardTopRowSwipeSettings.writeActions(context, updated);
                            } else {
                                GboardTopRowSwipeSettings.writeSlot(context, index, editedSlot);
                            }
                            safeRefresh(host);
                        },
                        () -> {
                            List<GboardTopRowSwipeSettings.SlotText> updated =
                                    new ArrayList<GboardTopRowSwipeSettings.SlotText>(
                                            GboardTopRowSwipeSettings.readActions(context));
                            int targetIndex = findActionIndex(updated, slot.id, index);
                            if (targetIndex >= 0 && targetIndex < updated.size()) {
                                updated.remove(targetIndex);
                                GboardTopRowSwipeSettings.writeActions(context, updated);
                                safeRefresh(host);
                            }
                        });
            } catch (Throwable throwable) {
                Log.w(TAG, "Failed to show Top Row Swipe slot editor", throwable);
            }
        }
    }

    static QuickJsGlobalManager globalScriptsPage(GboardTopRowSwipeStrings strings) {
        return new QuickJsGlobalManager(strings.globalJavaScriptTitle, strings.globalJavaScriptSummary,
                host -> new ShowGlobalJavaScriptEditorAction(host, strings));
    }

    static final class ShowGlobalJavaScriptEditorAction implements QuickJsGlobalManager.Editor {
        private final GboardPatchesSettingsContract.FeatureHost host;
        private final GboardTopRowSwipeStrings strings;

        ShowGlobalJavaScriptEditorAction(GboardPatchesSettingsContract.FeatureHost host,
                GboardTopRowSwipeStrings strings) {
            this.host = host;
            this.strings = strings;
        }

        void open(String id) {
            Script script = load().find(id);
            if (script != null) edit(script, draft -> save(load().with(draft)));
        }

        @Override
        public QuickJsGlobals load() {
            return GboardTopRowSwipeSettingsStore.readGlobals(
                    GboardTopRowSwipeSettings.preferences(host.getContext()));
        }

        @Override
        public void save(QuickJsGlobals globals) {
            GboardTopRowSwipeSettingsStore.writeGlobals(host.getContext(), globals);
        }

        @Override
        public void edit(Script script, Consumer<Script> onSave) {
            if (host.getContext() instanceof Activity activity && !activity.isFinishing()) {
                var page = new QuickJsGlobalEditor(activity, script, onSave, (draft, body) -> {
                    QuickJsGlobals globals = load().with(draft.enabled(true));
                    var limits = GboardTopRowSwipeSettings.readJavaScriptRuntimeLimits(activity);
                    String label = GboardTopRowSwipeSettings.readDebugErrors(activity)
                            ? draft.name : null;
                    return GboardTopRowSwipeSlotEditorDialog.testScript(activity, strings,
                            label, body, "",
                            Math.min(GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MS, limits.timeoutMaxMs),
                            globals, limits, "", 0, 0);
                }, (draft, body) -> QuickJsScriptEvaluator.checkSyntax(activity, draft, body));
                GboardPatchesSettingsContract.openFeature(host, page);
            }
        }

        @Override
        public void reorder(List<Script> scripts, Consumer<List<String>> onSave) {
            if (!(host.getContext() instanceof Activity activity)) return;
            List<GboardTopRowSwipeReorderDialog.Item> items = new ArrayList<>();
            for (Script script : scripts) {
                items.add(new GboardTopRowSwipeReorderDialog.Item(script.id, script.name,
                        GboardSettingsText.get(activity, script.enabled
                                ? R.string.gboard_patches_top_row_global_enabled
                                : R.string.gboard_patches_top_row_global_disabled)));
            }
            GboardTopRowSwipeReorderDialog.show(activity, strings.globalJavaScriptTitle,
                    strings.globalJavaScriptSummary, strings.saveButton, strings.cancelButton,
                    items, onSave::accept);
        }
    }

    static final class ShowJavaScriptRuntimeLimitsAction implements Runnable {
        private final GboardPatchesSettingsContract.FeatureHost host;
        private final GboardTopRowSwipeSettings.JavaScriptRuntimeLimits javaScriptRuntimeLimits;
        private final GboardTopRowSwipeStrings strings;

        ShowJavaScriptRuntimeLimitsAction(GboardPatchesSettingsContract.FeatureHost host,
                GboardTopRowSwipeSettings.JavaScriptRuntimeLimits javaScriptRuntimeLimits,
                GboardTopRowSwipeStrings strings) {
            this.host = host;
            this.javaScriptRuntimeLimits = javaScriptRuntimeLimits;
            this.strings = strings;
        }

        @Override
        public void run() {
            if (host == null || host.getContext() == null) {
                return;
            }
            Context context = host.getContext();
            if (!(context instanceof Activity activity) || activity.isFinishing()) {
                return;
            }
            try {
                showJavaScriptRuntimeLimitsDialog(activity, context, host,
                        javaScriptRuntimeLimits, strings);
            } catch (Throwable throwable) {
                Log.w(TAG, "Failed to show JavaScript runtime limits editor", throwable);
            }
        }
    }

    static final class ShowJavaScriptGuideDialogAction implements Runnable {
        private final GboardPatchesSettingsContract.FeatureHost host;
        private final String title;
        private final String message;
        private final GboardTopRowSwipeStrings strings;

        ShowJavaScriptGuideDialogAction(GboardPatchesSettingsContract.FeatureHost host,
                String title,
                String message,
                GboardTopRowSwipeStrings strings) {
            this.host = host;
            this.title = title;
            this.message = message;
            this.strings = strings;
        }

        @Override
        public void run() {
            if (host == null || host.getContext() == null) {
                return;
            }
            Context context = host.getContext();
            if (!(context instanceof Activity activity) || activity.isFinishing()) {
                return;
            }
            showInfoDialog(activity, title, message, strings);
        }
    }

    static final class ResetSlotsAction implements Runnable {
        private final GboardPatchesSettingsContract.FeatureHost host;
        private final GboardTopRowSwipeStrings strings;

        ResetSlotsAction(GboardPatchesSettingsContract.FeatureHost host,
                GboardTopRowSwipeStrings strings) {
            this.host = host;
            this.strings = strings;
        }

        @Override
        public void run() {
            if (host == null || host.getContext() == null) {
                return;
            }
            Context context = host.getContext();
            if (!(context instanceof Activity activity) || activity.isFinishing()) {
                return;
            }
            showResetGroupSlotsDialog(activity, context, host, strings);
        }
    }

    static final class ExportSlotsAction implements Runnable {
        private final GboardPatchesSettingsContract.FeatureHost host;
        private final GboardTopRowSwipeStrings strings;

        ExportSlotsAction(GboardPatchesSettingsContract.FeatureHost host,
                GboardTopRowSwipeStrings strings) {
            this.host = host;
            this.strings = strings;
        }

        @Override
        public void run() {
            if (host == null || host.getContext() == null) {
                return;
            }
            Context context = host.getContext();
            try {
                List<GboardTopRowSwipeSettings.SlotText> slots =
                        GboardTopRowSwipeSettings.readActions(context);
                List<GboardTopRowSwipeSettings.ActionGroup> groups =
                        GboardTopRowSwipeSettings.readGroups(context);
                int panelColumns = GboardTopRowSwipeSettings.readPanelColumns(context);
                QuickJsGlobals globals = GboardTopRowSwipeSettingsStore.readGlobals(
                        GboardTopRowSwipeSettings.preferences(context));
                GboardTopRowSwipeSettings.JavaScriptRuntimeLimits javaScriptRuntimeLimits =
                        GboardTopRowSwipeSettings.readJavaScriptRuntimeLimits(context);
                GboardPatchesSettingsContract.createTextDocument(host, 
                        EXPORT_FILE_NAME,
                        EXPORT_MIME_TYPE,
                        GboardTopRowSwipeSettingsImportExport.exportLibrary(globals,
                                javaScriptRuntimeLimits, groups, panelColumns, slots),
                        () -> Toast.makeText(
                                context,
                                strings.exportDoneMessage,
                                Toast.LENGTH_SHORT).show());
            } catch (Throwable throwable) {
                Log.w(TAG, "Failed to export Top Row Swipe slots", throwable);
            }
        }
    }

    static final class ImportSlotsAction implements Runnable {
        private final GboardPatchesSettingsContract.FeatureHost host;
        private final GboardTopRowSwipeStrings strings;

        ImportSlotsAction(GboardPatchesSettingsContract.FeatureHost host,
                GboardTopRowSwipeStrings strings) {
            this.host = host;
            this.strings = strings;
        }

        @Override
        public void run() {
            if (host == null || host.getContext() == null) {
                return;
            }
            Context context = host.getContext();
            if (!(context instanceof Activity activity)) {
                return;
            }
            try {
                GboardPatchesSettingsContract.DeferredTextDocumentConsumer reader = document ->
                        GboardTopRowSwipeUiSafety.run("Import settings", () ->
                                startImport(activity, host, document, strings));
                GboardPatchesSettingsContract.openTextDocument(host, IMPORT_MIME_TYPES, reader);
            } catch (Throwable throwable) {
                Log.w(TAG, "Failed to import Top Row Swipe slots", throwable);
            }
        }
    }

    private static int findActionIndex(
            List<GboardTopRowSwipeSettings.SlotText> actions,
            String id,
            int fallbackIndex) {
        if (actions == null) {
            return -1;
        }
        if (id != null && !id.isEmpty()) {
            for (int i = 0; i < actions.size(); i++) {
                GboardTopRowSwipeSettings.SlotText item = actions.get(i);
                if (item != null && id.equals(item.id)) {
                    return i;
                }
            }
            return -1;
        }
        return fallbackIndex >= 0 && fallbackIndex < actions.size() ? fallbackIndex : -1;
    }

    private static void safeRefresh(GboardPatchesSettingsContract.FeatureHost host) {
        if (host == null) {
            return;
        }
        try {
            GboardPatchesSettingsContract.refresh(host);
        } catch (Throwable throwable) {
            Log.w(TAG, "Failed to refresh Top Row Swipe settings", throwable);
        }
    }

    private static void showResetGroupSlotsDialog(Activity activity,
            Context context,
            GboardPatchesSettingsContract.FeatureHost host,
            GboardTopRowSwipeStrings strings) {
        try {
            List<GboardTopRowSwipeSettings.ActionGroup> groups =
                    GboardTopRowSwipeSettings.readGroups(context);
            List<GboardTopRowSwipeSettings.SlotText> actions =
                    GboardTopRowSwipeSettings.readActions(context);
            if (groups.isEmpty()) {
                return;
            }
            String[] labels = new String[groups.size()];
            int[] counts = new int[groups.size()];
            for (int index = 0; index < groups.size(); index++) {
                GboardTopRowSwipeSettings.ActionGroup group = groups.get(index);
                int count = 0;
                for (GboardTopRowSwipeSettings.SlotText action : actions) {
                    if (action != null && group.id.equals(action.groupId)) {
                        count++;
                    }
                }
                counts[index] = count;
                labels[index] = strings.groupDisplayName(group) + " (" + count + ")";
            }
            new AlertDialog.Builder(activity)
                    .setTitle(strings.resetPickGroupTitle)
                    .setItems(labels, GboardTopRowSwipeUiSafety.dialogClick("GboardTopRowSwipeSlotActions setItems", (dialog, which) -> {
                        if (which < 0 || which >= groups.size()) {
                            return;
                        }
                        GboardTopRowSwipeSettings.ActionGroup selectedGroup = groups.get(which);
                        boolean isDefault =
                                GboardTopRowSwipeSettings.DEFAULT_GROUP_ID.equals(selectedGroup.id);
                        if (!isDefault && counts[which] == 0) {
                            Toast.makeText(activity, strings.groupEmptyMessage,
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        showResetGroupConfirmDialog(
                                activity, context, host, strings, selectedGroup, isDefault);
                    }))
                    .setNegativeButton(strings.cancelButton, null)
                    .show();
        } catch (Throwable throwable) {
            Log.w(TAG, "Failed to show reset group slots dialog", throwable);
        }
    }

    private static void showResetGroupConfirmDialog(Activity activity,
            Context context,
            GboardPatchesSettingsContract.FeatureHost host,
            GboardTopRowSwipeStrings strings,
            GboardTopRowSwipeSettings.ActionGroup group,
            boolean isDefault) {
        if (activity == null || activity.isFinishing() || group == null) {
            return;
        }
        String groupName = strings.groupDisplayName(group);
        String message = isDefault
                ? strings.resetConfirmDefaultMessage(groupName)
                : strings.resetConfirmCustomMessage(groupName);
        new AlertDialog.Builder(activity)
                .setTitle(strings.resetConfirmTitle(groupName))
                .setMessage(message)
                .setPositiveButton(strings.resetButton, GboardTopRowSwipeUiSafety.dialogClick("GboardTopRowSwipeSlotActions setPositiveButton", (dialog, which) -> {
                    try {
                        GboardTopRowSwipeSettings.resetGroupSlots(context, group.id);
                        Toast.makeText(activity, strings.resetDoneMessage(groupName),
                                Toast.LENGTH_SHORT).show();
                    } catch (Throwable throwable) {
                        Log.w(TAG, "Failed to reset Top Row Swipe group slots", throwable);
                    }
                    safeRefresh(host);
                }))
                .setNegativeButton(strings.cancelButton, null)
                .show();
    }

    private static long importGeneration;

    private static void startImport(Activity activity, GboardPatchesSettingsContract.FeatureHost host,
            java.util.concurrent.Callable<String> document, GboardTopRowSwipeStrings strings) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        long generation = ++importGeneration;
        var preferences = GboardTopRowSwipeSettingsStore.preferences(activity);
        if (preferences == null) {
            showImportError(activity, strings, strings.importFailedSummary);
            return;
        }
        var before = preferences.getAll();
        QuickJsTestReport.<Runnable>runAttached(activity.getWindow().getDecorView(), () -> {
            try {
                String text = document.call();
                if (Thread.currentThread().isInterrupted()) return null;
                var imported = GboardTopRowSwipeSettingsImportExport.parseExportedSettings(
                        text, strings.defaultGroupName);
                var editor = GboardTopRowSwipeSettingsImportExport.prepareImport(preferences, imported);
                boolean high = imported.javaScriptRuntimeLimits.exceedsDefaults();
                return () -> {
                    // Never overwrite edits made while the document provider was busy.
                    if (libraryChanged(before, preferences.getAll())) {
                        showImportError(activity, strings, strings.importFailedSummary);
                        return;
                    }
                    editor.apply();
                    GboardTopRowSwipeSettingsStore.scheduleLocalMirrorSync(activity);
                    String message = high ? strings.importDoneMessage + "\n" + GboardSettingsText.get(
                            activity, R.string.gboard_snippets_high_limits) : strings.importDoneMessage;
                    Toast.makeText(activity, message, high ? Toast.LENGTH_LONG : Toast.LENGTH_SHORT).show();
                    safeRefresh(host);
                };
            } catch (SnippetImportError error) {
                return () -> showImportError(activity, strings, error.describe(activity));
            } catch (IllegalArgumentException invalid) {
                return () -> showImportError(activity, strings, strings.importInvalidSummary);
            } catch (Throwable unavailable) {
                return null;
            }
        }, result -> {
            if (generation != importGeneration || activity.isDestroyed() || activity.isFinishing()) return;
            try {
                if (result != null) {
                    result.run();
                    return;
                }
            } catch (Throwable unavailable) {
                // Provider errors can contain private document contents.
            }
            showImportError(activity, strings, strings.importFailedSummary);
        }, task -> new Thread(task, "snippets-import"), false);
    }

    private static boolean libraryChanged(Map<String, ?> before, Map<String, ?> now) {
        for (String key : List.of(GboardTopRowSwipeSettings.PREF_KEY_GLOBAL_SCRIPTS,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_GLOBAL_JAVA_SCRIPT,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_GROUPS_JSON,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_ACTIONS_JSON,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_PANEL_COLUMNS,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_TIMEOUT_MAX_MS,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_MEMORY_LIMIT_BYTES,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_MAX_STACK_BYTES,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_RESPONSE_BODY_LIMIT_BYTES,
                GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_STORAGE_LIMIT_BYTES)) {
            if (!java.util.Objects.equals(before.get(key), now.get(key))) return true;
        }
        return false;
    }

    private static void showImportError(Activity activity,
            GboardTopRowSwipeStrings strings,
            String message) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        new AlertDialog.Builder(activity)
                .setTitle(strings.importFailedTitle)
                .setMessage(message)
                .setNeutralButton(GboardSettingsText.get(activity, R.string.gboard_patches_interactive_copy),
                        GboardTopRowSwipeUiSafety.dialogClick("Copy import error",
                                (dialog, which) -> QuickJsResultPanel.copy(activity, message)))
                .setPositiveButton(strings.closeButton, null)
                .show();
    }

    private static void showInfoDialog(Activity activity,
            String title,
            String message,
            GboardTopRowSwipeStrings strings) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        new AlertDialog.Builder(activity)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(strings.closeButton, null)
                .show();
    }

    private static void showJavaScriptRuntimeLimitsDialog(Activity activity,
            Context context,
            GboardPatchesSettingsContract.FeatureHost host,
            GboardTopRowSwipeSettings.JavaScriptRuntimeLimits initialLimits,
            GboardTopRowSwipeStrings strings) {
        GboardTopRowSwipeSettings.JavaScriptRuntimeLimits limits = initialLimits != null
                ? initialLimits : GboardTopRowSwipeSettings.defaultJavaScriptRuntimeLimits();

        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        int dialogHorizontalPadding = dp(activity, 20);
        int dialogVerticalPadding = dp(activity, 16);
        content.setPadding(dialogHorizontalPadding, dialogVerticalPadding,
                dialogHorizontalPadding, dialogVerticalPadding);

        var defaults = GboardTopRowSwipeSettings.defaultJavaScriptRuntimeLimits();
        QuickJsLimitField responseBodyLimitInput = new QuickJsLimitField(activity,
                limits.responseBodyLimitBytes, 1024, defaults.responseBodyLimitBytes,
                strings.javaScriptRuntimeResponseBodyLimitHint);
        QuickJsLimitField timeoutMaxInput = new QuickJsLimitField(activity,
                limits.timeoutMaxMs, 1, defaults.timeoutMaxMs,
                strings.javaScriptRuntimeTimeoutMaxHint);
        QuickJsLimitField memoryLimitInput = new QuickJsLimitField(activity,
                limits.memoryLimitBytes, 1024 * 1024, defaults.memoryLimitBytes,
                strings.javaScriptRuntimeMemoryLimitHint);
        QuickJsLimitField maxStackInput = new QuickJsLimitField(activity,
                limits.maxStackBytes, 1024, defaults.maxStackBytes,
                strings.javaScriptRuntimeMaxStackHint);
        QuickJsLimitField storageLimitInput = new QuickJsLimitField(activity,
                limits.storageLimitBytes, 1024, defaults.storageLimitBytes,
                strings.javaScriptRuntimeStorageLimitHint);

        addLabeledField(content, activity, strings.javaScriptRuntimeResponseBodyLimitLabel,
                responseBodyLimitInput);
        addLabeledField(content, activity, strings.javaScriptRuntimeTimeoutMaxLabel,
                timeoutMaxInput);
        addLabeledField(content, activity, strings.javaScriptRuntimeMemoryLimitLabel,
                memoryLimitInput);
        addLabeledField(content, activity, strings.javaScriptRuntimeMaxStackLabel,
                maxStackInput);
        addLabeledField(content, activity, strings.javaScriptRuntimeStorageLimitLabel,
                storageLimitInput);

        ScrollView scrollView = new ScrollView(activity);
        scrollView.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        List<QuickJsLimitField> fields = List.of(responseBodyLimitInput, timeoutMaxInput,
                memoryLimitInput, maxStackInput, storageLimitInput);
        TextView warning = buildLabel(activity, GboardSettingsText.get(activity,
                R.string.gboard_snippets_high_limits));
        warning.setPadding(dialogHorizontalPadding, dp(activity, 8), dialogHorizontalPadding,
                dp(activity, 8));
        warning.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        Runnable update = () -> warning.setVisibility(fields.stream().anyMatch(QuickJsLimitField::exceedsDefault)
                ? View.VISIBLE : View.GONE);
        for (var field : fields) field.onChange(update);
        update.run();

        LinearLayout form = new LinearLayout(activity);
        form.setOrientation(LinearLayout.VERTICAL);
        form.addView(scrollView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        form.addView(warning);
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(strings.javaScriptRuntimeLimitsDialogTitle)
                .setView(form)
                .setPositiveButton(strings.saveButton, null)
                .setNeutralButton(strings.resetButton, null)
                .setNegativeButton(strings.cancelButton, null)
                .create();
        dialog.setOnShowListener(GboardTopRowSwipeUiSafety.show("Show runtime limits", ignored -> {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(
                    GboardTopRowSwipeUiSafety.click("Reset runtime limits", view ->
                            fields.forEach(QuickJsLimitField::reset)));
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(
                    GboardTopRowSwipeUiSafety.click("Save runtime limits", view -> {
                        String error = strings.javaScriptRuntimeDialogError;
                        GboardTopRowSwipeSettings.JavaScriptRuntimeLimits edited;
                        try {
                            edited = new GboardTopRowSwipeSettings.JavaScriptRuntimeLimits(
                                    responseBodyLimitInput.read(error), timeoutMaxInput.read(error),
                                    memoryLimitInput.read(error), maxStackInput.read(error), storageLimitInput.read(error));
                        } catch (IllegalArgumentException invalid) {
                            return;
                        }
                        GboardTopRowSwipeSettings.writeJavaScriptRuntimeLimits(context, edited);
                        safeRefresh(host);
                        dialog.dismiss();
                    }));
        }));
        dialog.show();
    }

    private static void showManageGroupsDialog(Activity activity,
            Context context,
            GboardPatchesSettingsContract.FeatureHost host,
            GboardTopRowSwipeStrings strings) {
        List<GboardTopRowSwipeSettings.ActionGroup> groups =
                GboardTopRowSwipeSettings.readGroups(context);
        List<GboardTopRowSwipeSettings.SlotText> actions =
                GboardTopRowSwipeSettings.readActions(context);
        String[] labels = new String[groups.size()];
        for (int index = 0; index < groups.size(); index++) {
            GboardTopRowSwipeSettings.ActionGroup group = groups.get(index);
            int count = 0;
            for (GboardTopRowSwipeSettings.SlotText action : actions) {
                if (group.id.equals(action.groupId)) {
                    count++;
                }
            }
            labels[index] = strings.groupDisplayName(group) + " (" + count + ")"
                    + (group.columns > 0 ? " · " + strings.panelColumnsOption(group.columns) : "");
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                .setTitle(strings.manageGroupsTitle)
                .setItems(labels, GboardTopRowSwipeUiSafety.dialogClick("GboardTopRowSwipeSlotActions setItems", (dialog, which) -> {
                    if (which >= 0 && which < groups.size()) {
                        showEditGroupDialog(activity, context, host, strings, groups.get(which));
                    }
                }))
                .setNegativeButton(strings.closeButton, null);
        builder.setPositiveButton(strings.groupAddButton,
                GboardTopRowSwipeUiSafety.dialogClick("Add group",
                        (d, w) -> showAddGroupDialog(activity, context, host, strings)));
        if (groups.size() > 1) {
            builder.setNeutralButton(strings.groupReorderButton,
                    GboardTopRowSwipeUiSafety.dialogClick("GboardTopRowSwipeSlotActions setNeutralButton", (d, w) -> showReorderGroupsDialog(activity, context, host, strings)));
        }
        builder.show();
    }

    interface GroupCreatedCallback {
        void onCreated(String newGroupId);
    }

    private static Spinner addGroupColumnsSelector(LinearLayout container, Context context,
            GboardTopRowSwipeStrings strings, int override) {
        Context viewContext = container.getContext();
        TextView label = new TextView(viewContext);
        label.setText(strings.panelColumnsTitle);
        label.setPadding(0, dp(viewContext, 12), 0, 0);
        container.addView(label);
        String[] options = new String[GboardTopRowSwipeSettings.MAX_PANEL_COLUMNS + 1];
        options[0] = strings.inheritColumns + " ("
                + strings.panelColumnsOption(GboardTopRowSwipeSettings.readPanelColumns(context))
                + ")";
        for (int i = 1; i < options.length; i++) {
            options[i] = strings.panelColumnsOption(i);
        }
        Spinner selector = new Spinner(viewContext);
        selector.setId(View.generateViewId());
        label.setLabelFor(selector.getId());
        selector.setMinimumHeight(dp(viewContext, 48));
        ArrayAdapter<String> adapter = new ArrayAdapter<>(viewContext,
                android.R.layout.simple_spinner_item, options);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        selector.setAdapter(adapter);
        selector.setSelection(override);
        container.addView(selector);
        return selector;
    }

    private static void showAddGroupDialog(Activity activity,
            Context context,
            GboardPatchesSettingsContract.FeatureHost host,
            GboardTopRowSwipeStrings strings) {
        showAddGroupDialogWithCallback(activity, context, host, strings, null);
    }

    static void showAddGroupDialogWithCallback(Activity activity,
            Context context,
            GboardPatchesSettingsContract.FeatureHost host,
            GboardTopRowSwipeStrings strings,
            GroupCreatedCallback createdCallback) {
        EditText input = new EditText(activity);
        input.setSingleLine(true);
        input.setHint(strings.groupNameHint);
        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(activity, 20), dp(activity, 12), dp(activity, 20), 0);
        container.addView(input);
        Spinner columns = addGroupColumnsSelector(container, context, strings, 0);

        new AlertDialog.Builder(activity)
                .setTitle(strings.groupAddButton)
                .setView(container)
                .setPositiveButton(strings.saveButton, GboardTopRowSwipeUiSafety.dialogClick("GboardTopRowSwipeSlotActions setPositiveButton", (d, w) -> {
                    String name = input.getText() != null ? input.getText().toString().trim() : "";
                    if (name.isEmpty()) {
                        return;
                    }
                    List<GboardTopRowSwipeSettings.ActionGroup> updated =
                            new ArrayList<GboardTopRowSwipeSettings.ActionGroup>(
                                    GboardTopRowSwipeSettings.readGroups(context));
                    String newId = GboardTopRowSwipeSettings.nextGroupId(updated);
                    updated.add(new GboardTopRowSwipeSettings.ActionGroup(
                            newId, name, columns.getSelectedItemPosition()));
                    GboardTopRowSwipeSettings.writeGroups(context, updated);
                    if (createdCallback != null) {
                        createdCallback.onCreated(newId);
                    }
                    safeRefresh(host);
                }))
                .setNegativeButton(strings.cancelButton, null)
                .show();
    }

    private static void showEditGroupDialog(Activity activity,
            Context context,
            GboardPatchesSettingsContract.FeatureHost host,
            GboardTopRowSwipeStrings strings,
            GboardTopRowSwipeSettings.ActionGroup group) {
        EditText input = new EditText(activity);
        input.setSingleLine(true);
        input.setHint(strings.groupNameHint);
        // Keep the unnamed default group localized when only its layout changes.
        if (group.name.isEmpty()) {
            input.setHint(strings.groupDisplayName(group));
        } else {
            input.setText(group.name);
        }
        input.setSelection(input.getText().length());
        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(activity, 20), dp(activity, 12), dp(activity, 20), 0);
        container.addView(input);
        Spinner columns = addGroupColumnsSelector(container, context, strings, group.columns);

        boolean isDefault = GboardTopRowSwipeSettings.DEFAULT_GROUP_ID.equals(group.id);
        AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                .setTitle(strings.groupRenameTitle)
                .setView(container)
                .setPositiveButton(strings.saveButton, GboardTopRowSwipeUiSafety.dialogClick("GboardTopRowSwipeSlotActions setPositiveButton", (d, w) -> {
                    String name = input.getText() != null ? input.getText().toString().trim() : "";
                    if (!isDefault && name.isEmpty()) {
                        return;
                    }
                    List<GboardTopRowSwipeSettings.ActionGroup> updated =
                            new ArrayList<GboardTopRowSwipeSettings.ActionGroup>(
                                    GboardTopRowSwipeSettings.readGroups(context));
                    for (int i = 0; i < updated.size(); i++) {
                        if (group.id.equals(updated.get(i).id)) {
                            updated.set(i, new GboardTopRowSwipeSettings.ActionGroup(
                                    group.id, name, columns.getSelectedItemPosition()));
                            break;
                        }
                    }
                    GboardTopRowSwipeSettings.writeGroups(context, updated);
                    safeRefresh(host);
                }))
                .setNegativeButton(strings.cancelButton, null);
        if (!isDefault) {
            builder.setNeutralButton(strings.groupDeleteButton, GboardTopRowSwipeUiSafety.dialogClick("GboardTopRowSwipeSlotActions setNeutralButton", (d, w) -> {
                List<GboardTopRowSwipeSettings.ActionGroup> updated =
                        new ArrayList<GboardTopRowSwipeSettings.ActionGroup>();
                for (GboardTopRowSwipeSettings.ActionGroup existing :
                        GboardTopRowSwipeSettings.readGroups(context)) {
                    if (!group.id.equals(existing.id)) {
                        updated.add(existing);
                    }
                }
                GboardTopRowSwipeSettings.writeGroups(context, updated);
                safeRefresh(host);
            }));
        }
        builder.show();
    }

    private static void showReorderGroupsDialog(Activity activity,
            Context context,
            GboardPatchesSettingsContract.FeatureHost host,
            GboardTopRowSwipeStrings strings) {
        List<GboardTopRowSwipeSettings.ActionGroup> groups =
                GboardTopRowSwipeSettings.readGroups(context);
        Map<String, GboardTopRowSwipeSettings.ActionGroup> byId =
                new LinkedHashMap<String, GboardTopRowSwipeSettings.ActionGroup>();
        List<GboardTopRowSwipeReorderDialog.Item> items =
                new ArrayList<GboardTopRowSwipeReorderDialog.Item>(groups.size());
        for (GboardTopRowSwipeSettings.ActionGroup group : groups) {
            byId.put(group.id, group);
            items.add(new GboardTopRowSwipeReorderDialog.Item(
                    group.id, strings.groupDisplayName(group), ""));
        }
        GboardTopRowSwipeReorderDialog.show(
                activity,
                strings.groupReorderButton,
                strings.groupReorderMessage,
                strings.saveButton,
                strings.cancelButton,
                items,
                reorderedIds -> {
                    List<GboardTopRowSwipeSettings.ActionGroup> reordered =
                            new ArrayList<GboardTopRowSwipeSettings.ActionGroup>();
                    for (String id : reorderedIds) {
                        GboardTopRowSwipeSettings.ActionGroup found = byId.get(id);
                        if (found != null) {
                            reordered.add(found);
                        }
                    }
                    if (!reordered.isEmpty()) {
                        GboardTopRowSwipeSettings.writeGroups(context, reordered);
                        safeRefresh(host);
                    }
                });
    }

    private static void showJavaScriptStorageDialog(Activity activity,
            Context context,
            GboardPatchesSettingsContract.FeatureHost host,
            GboardTopRowSwipeStrings strings) {
        String storageJson = GboardTopRowSwipeSettings.readJavaScriptStorageJson(context);
        Map<String, String> entries = GboardTopRowSwipeStorage.parseJson(storageJson);
        int usedBytes = GboardTopRowSwipeStorage.measureUsedBytes(entries);
        int limitBytes = GboardTopRowSwipeSettings.readJavaScriptRuntimeLimits(context)
                .storageLimitBytes;
        String header = strings.javaScriptStorageSummary(entries.size(), usedBytes, limitBytes);

        if (entries.isEmpty()) {
            new AlertDialog.Builder(activity)
                    .setTitle(strings.javaScriptStorageTitle)
                    .setMessage(header + "\n\n" + strings.javaScriptStorageEmpty)
                    .setPositiveButton(strings.closeButton, null)
                    .show();
            return;
        }

        List<String> keys = new ArrayList<String>(entries.keySet());
        String[] labels = new String[keys.size()];
        for (int i = 0; i < keys.size(); i++) {
            String key = keys.get(i);
            String val = entries.get(key);
            String preview = val != null && val.length() > 48
                    ? val.substring(0, 45) + "..." : (val != null ? val : "");
            labels[i] = key + " = " + preview.replace('\n', ' ');
        }

        new AlertDialog.Builder(activity)
                .setTitle(strings.javaScriptStorageTitle + " (" + header + ")")
                .setItems(labels, GboardTopRowSwipeUiSafety.dialogClick(
                        "GboardTopRowSwipeSlotActions storage item", (d, which) -> {
                    if (which >= 0 && which < keys.size()) {
                        String key = keys.get(which);
                        showJavaScriptStorageEntryDialog(activity, context, host, strings,
                                key, entries.get(key));
                    }
                }))
                .setNeutralButton(strings.javaScriptStorageClearAll, GboardTopRowSwipeUiSafety.dialogClick("GboardTopRowSwipeSlotActions setNeutralButton", (d, w) -> {
                    GboardTopRowSwipeSettings.clearJavaScriptStorage(context);
                    Toast.makeText(activity, strings.javaScriptStorageCleared,
                            Toast.LENGTH_SHORT).show();
                    safeRefresh(host);
                }))
                .setPositiveButton(strings.closeButton, null)
                .show();
    }

    private static void showJavaScriptStorageEntryDialog(Activity activity,
            Context context,
            GboardPatchesSettingsContract.FeatureHost host,
            GboardTopRowSwipeStrings strings,
            String originalKey,
            String originalValue) {
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        int dialogHorizontalPadding = dp(activity, 20);
        int dialogVerticalPadding = dp(activity, 16);
        content.setPadding(dialogHorizontalPadding, dialogVerticalPadding,
                dialogHorizontalPadding, dialogVerticalPadding);

        EditText keyInput = new EditText(activity);
        keyInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        keyInput.setSingleLine(true);
        keyInput.setText(originalKey != null ? originalKey : "");

        EditText valueInput = new EditText(activity);
        valueInput.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        valueInput.setSingleLine(false);
        valueInput.setMinLines(3);
        valueInput.setMaxLines(10);
        valueInput.setGravity(Gravity.TOP | Gravity.START);
        valueInput.setText(originalValue != null ? originalValue : "");

        addLabeledField(content, activity, strings.javaScriptStorageKeyLabel, keyInput);
        addLabeledField(content, activity, strings.javaScriptStorageValueLabel, valueInput);

        ScrollView scrollView = new ScrollView(activity);
        scrollView.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(strings.javaScriptStorageEditTitle)
                .setView(scrollView)
                .setNeutralButton(strings.javaScriptStorageDeleteEntry,
                        GboardTopRowSwipeUiSafety.dialogClick(
                                "GboardTopRowSwipeSlotActions storage delete", (d, w) -> {
                    GboardTopRowSwipeSettingsStore.editStorageEntry(context, originalKey, null, null);
                    safeRefresh(host);
                    showJavaScriptStorageDialog(activity, context, host, strings);
                }))
                .setNegativeButton(strings.cancelButton,
                        GboardTopRowSwipeUiSafety.dialogClick(
                                "GboardTopRowSwipeSlotActions storage cancel",
                                (d, w) -> showJavaScriptStorageDialog(
                                        activity, context, host, strings)))
                .setPositiveButton(strings.saveButton, null)
                .create();
        dialog.setOnShowListener(GboardTopRowSwipeUiSafety.show(
                "GboardTopRowSwipeSlotActions storage show",
                ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                        .setOnClickListener(GboardTopRowSwipeUiSafety.click(
                                "GboardTopRowSwipeSlotActions storage save", view -> {
                    var result = GboardTopRowSwipeSettingsStore.editStorageEntry(context, originalKey,
                            keyInput.getText().toString(), valueInput.getText().toString());
                    if (result != GboardTopRowSwipeStorage.EditResult.SAVED) {
                        String error = result == GboardTopRowSwipeStorage.EditResult.DUPLICATE_KEY
                                ? strings.javaScriptStorageKeyExists
                                : result == GboardTopRowSwipeStorage.EditResult.OVER_LIMIT
                                        ? strings.javaScriptStorageLimitError
                                        : strings.javaScriptStorageKeyError;
                        Toast.makeText(activity, error, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    safeRefresh(host);
                    dialog.dismiss();
                    showJavaScriptStorageDialog(activity, context, host, strings);
                }))));
        GboardTopRowSwipeUiSafety.run("GboardTopRowSwipeSlotActions storage open", dialog::show);
    }

    private static TextView buildLabel(Context context, String text) {
        TextView label = new TextView(context);
        label.setText(text);
        label.setTextSize(14f);
        return label;
    }

    private static void addLabeledField(LinearLayout content, Context context, String labelText,
            EditText input) {
        TextView label = buildLabel(context, labelText);
        if (content.getChildCount() > 0) {
            LinearLayout.LayoutParams spacing = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            spacing.topMargin = dp(context, 12);
            label.setLayoutParams(spacing);
        }
        content.addView(label);
        content.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private static int dp(Context context, int value) {
        float density = context != null && context.getResources() != null
                ? context.getResources().getDisplayMetrics().density : 1f;
        return Math.round(value * density);
    }
}
