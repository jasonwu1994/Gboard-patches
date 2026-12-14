package dev.jason.gboardpatches.extension.toprowswipe;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.method.KeyListener;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;

final class GboardTopRowSwipeSlotActions {
    private static final String TAG = "GboardPatches";
    static final String QUICK_JS_NG_DOCS_URL = "https://quickjs-ng.github.io/quickjs/";
    private static final String EXPORT_FILE_NAME = "gboard-snippets-scripts.json";
    private static final String EXPORT_MIME_TYPE = "application/json";
    private static final int EXAMPLE_CODE_COLLAPSED_MAX_LINES = 3;
    private static final String[] IMPORT_MIME_TYPES = {
            "application/json",
            "text/json",
            "text/plain"
    };

    private GboardTopRowSwipeSlotActions() {
    }

    static String globalJavaScriptSummary(String globalJavaScript) {
        return GboardTopRowSwipeStrings.from(null).globalJavaScriptSummary(globalJavaScript);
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

    static final class ShowAddActionDialogAction implements Runnable {
        private final GboardPatchesSettingsContract.FeatureHost host;
        private final GboardTopRowSwipeStrings strings;
        private final String initialGroupId;

        ShowAddActionDialogAction(GboardPatchesSettingsContract.FeatureHost host,
                GboardTopRowSwipeStrings strings) {
            this(host, strings, GboardTopRowSwipeSettings.DEFAULT_GROUP_ID);
        }

        ShowAddActionDialogAction(GboardPatchesSettingsContract.FeatureHost host,
                GboardTopRowSwipeStrings strings,
                String initialGroupId) {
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
                if (current.size() >= GboardTopRowSwipeSettings.MAX_ACTION_COUNT) {
                    return;
                }
                List<GboardTopRowSwipeSettings.ActionGroup> groups =
                        GboardTopRowSwipeSettings.readGroups(context);
                GboardTopRowSwipeSettings.SlotText draft = new GboardTopRowSwipeSettings.SlotText(
                        GboardTopRowSwipeSettings.nextActionId(current),
                        initialGroupId,
                        "",
                        "",
                        false,
                        "",
                        GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MS);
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
                List<GboardTopRowSwipeSettings.SlotText> currentActions =
                        GboardTopRowSwipeSettings.readActions(context);
                boolean canDelete = currentActions.size() > 1;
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
                        canDelete ? () -> {
                            List<GboardTopRowSwipeSettings.SlotText> updated =
                                    new ArrayList<GboardTopRowSwipeSettings.SlotText>(
                                            GboardTopRowSwipeSettings.readActions(context));
                            int targetIndex = findActionIndex(updated, slot.id, index);
                            if (targetIndex >= 0 && targetIndex < updated.size()
                                    && updated.size() > 1) {
                                updated.remove(targetIndex);
                                GboardTopRowSwipeSettings.writeActions(context, updated);
                                safeRefresh(host);
                            }
                        } : null);
            } catch (Throwable throwable) {
                Log.w(TAG, "Failed to show Top Row Swipe slot editor", throwable);
            }
        }
    }

    static final class ShowGlobalJavaScriptEditorAction implements Runnable {
        private final GboardPatchesSettingsContract.FeatureHost host;
        private final String globalJavaScript;
        private final GboardTopRowSwipeStrings strings;

        ShowGlobalJavaScriptEditorAction(GboardPatchesSettingsContract.FeatureHost host,
                String globalJavaScript,
                GboardTopRowSwipeStrings strings) {
            this.host = host;
            this.globalJavaScript = globalJavaScript;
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
                showGlobalJavaScriptDialog(activity, context, host, globalJavaScript, strings);
            } catch (Throwable throwable) {
                Log.w(TAG, "Failed to show Global JavaScript editor", throwable);
            }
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

    static final class ShowJavaScriptExamplesDialogAction implements Runnable {
        private final GboardPatchesSettingsContract.FeatureHost host;
        private final GboardTopRowSwipeStrings strings;

        ShowJavaScriptExamplesDialogAction(GboardPatchesSettingsContract.FeatureHost host,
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
            showJavaScriptExamplesDialog(activity, host, strings);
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
                String globalJavaScript = GboardTopRowSwipeSettings.readGlobalJavaScript(context);
                GboardTopRowSwipeSettings.JavaScriptRuntimeLimits javaScriptRuntimeLimits =
                        GboardTopRowSwipeSettings.readJavaScriptRuntimeLimits(context);
                GboardPatchesSettingsContract.createTextDocument(host, 
                        EXPORT_FILE_NAME,
                        EXPORT_MIME_TYPE,
                        GboardTopRowSwipeSettings.exportSettings(globalJavaScript,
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
                GboardPatchesSettingsContract.openTextDocument(host, 
                        IMPORT_MIME_TYPES,
                        text -> importSlotsFromText(activity, context, host, text, strings));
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

    private static void importSlotsFromText(Activity activity, Context context,
            GboardPatchesSettingsContract.FeatureHost host, String text,
            GboardTopRowSwipeStrings strings) {
        try {
            GboardTopRowSwipeSettings.ExportedSettings imported =
                    GboardTopRowSwipeSettings.parseExportedSettings(text);
            GboardTopRowSwipeSettings.writeImportedSettings(context, imported);
            Toast.makeText(context, strings.importDoneMessage, Toast.LENGTH_SHORT).show();
            safeRefresh(host);
        } catch (IllegalArgumentException exception) {
            showImportError(activity, strings, strings.importInvalidSummary);
        } catch (Throwable throwable) {
            Log.w(TAG, "Failed to apply imported Top Row Swipe slots", throwable);
            showImportError(activity, strings, strings.importFailedSummary);
        }
    }

    private static void showImportError(Activity activity,
            GboardTopRowSwipeStrings strings,
            String message) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        new AlertDialog.Builder(activity)
                .setTitle(strings.importFailedTitle)
                .setMessage(message)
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

    private static void showJavaScriptExamplesDialog(Activity activity,
            GboardPatchesSettingsContract.FeatureHost host,
            GboardTopRowSwipeStrings strings) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        int horizontalPadding = dp(activity, 20);
        int verticalPadding = dp(activity, 16);
        content.setPadding(horizontalPadding, verticalPadding,
                horizontalPadding, verticalPadding);

        for (JavaScriptExampleSnippet example : buildJavaScriptExamples(strings)) {
            addJavaScriptExampleCard(activity, host, content, example, strings);
        }

        ScrollView scrollView = new ScrollView(activity);
        scrollView.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(activity)
                .setTitle(strings.javaScriptGuideExamplesDialogTitle)
                .setView(scrollView)
                .setPositiveButton(strings.closeButton, null)
                .show();
    }

    private static void addJavaScriptExampleCard(Activity activity,
            GboardPatchesSettingsContract.FeatureHost host,
            LinearLayout parent,
            JavaScriptExampleSnippet example,
            GboardTopRowSwipeStrings strings) {
        if (activity == null || parent == null || example == null) {
            return;
        }
        ExampleCardPalette palette = ExampleCardPalette.from(activity);
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundedCardBackground(
                palette.cardBackground,
                palette.cardStroke,
                dp(activity, 1),
                dp(activity, 12)));
        int cardPadding = dp(activity, 12);
        card.setPadding(cardPadding, cardPadding, cardPadding, cardPadding);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        if (parent.getChildCount() > 0) {
            cardParams.topMargin = dp(activity, 12);
        }

        TextView titleView = new TextView(activity);
        titleView.setText(example.title);
        titleView.setTextSize(15f);
        titleView.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        titleView.setTextColor(palette.titleColor);

        TextView summaryView = new TextView(activity);
        summaryView.setText(example.summary);
        summaryView.setTextSize(13.5f);
        summaryView.setTextColor(palette.summaryColor);
        LinearLayout.LayoutParams summaryParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        summaryParams.topMargin = dp(activity, 6);
        summaryView.setLayoutParams(summaryParams);

        TextView codeView = new TextView(activity);
        codeView.setText(example.code);
        codeView.setTextSize(12.5f);
        codeView.setTextColor(palette.codeColor);
        codeView.setTypeface(Typeface.MONOSPACE);
        codeView.setTextIsSelectable(true);
        codeView.setHorizontallyScrolling(true);
        codeView.setHorizontalScrollBarEnabled(true);
        LinearLayout.LayoutParams codeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        codeParams.topMargin = dp(activity, 10);
        HorizontalScrollView codeScrollView = new HorizontalScrollView(activity);
        codeScrollView.setHorizontalScrollBarEnabled(true);
        codeScrollView.setBackground(roundedCardBackground(
                palette.codeBackground,
                palette.codeStroke,
                dp(activity, 1),
                dp(activity, 8)));
        int codePadding = dp(activity, 10);
        codeScrollView.setPadding(codePadding, codePadding, codePadding, codePadding);
        codeScrollView.setLayoutParams(codeParams);
        codeScrollView.addView(codeView, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        Button toggleButton = buildExampleCodeToggleButton(activity, strings);
        boolean shouldCollapseCode =
                example.codeLineCount() > EXAMPLE_CODE_COLLAPSED_MAX_LINES;
        if (shouldCollapseCode) {
            codeView.setMaxLines(EXAMPLE_CODE_COLLAPSED_MAX_LINES);
            toggleButton.setText(strings.javaScriptGuideExamplesExpandButton);
            toggleButton.setOnClickListener(GboardTopRowSwipeUiSafety.click("GboardTopRowSwipeSlotActions setOnClickListener", view -> {
                boolean expanded = codeView.getMaxLines() > EXAMPLE_CODE_COLLAPSED_MAX_LINES;
                if (expanded) {
                    codeView.setMaxLines(EXAMPLE_CODE_COLLAPSED_MAX_LINES);
                    toggleButton.setText(strings.javaScriptGuideExamplesExpandButton);
                    return;
                }
                codeView.setMaxLines(Integer.MAX_VALUE);
                toggleButton.setText(strings.javaScriptGuideExamplesCollapseButton);
            }));
        }

        LinearLayout actionRow = new LinearLayout(activity);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams actionRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        actionRowParams.topMargin = dp(activity, 10);

        TextView copyButton = buildExampleActionPill(
                activity, strings.javaScriptGuideExamplesCopyButton, false);
        copyButton.setOnClickListener(GboardTopRowSwipeUiSafety.click("GboardTopRowSwipeSlotActions setOnClickListener", view -> {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            copyJavaScriptExampleToClipboard(activity, example, strings);
        }));
        LinearLayout.LayoutParams copyParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        actionRow.addView(copyButton, copyParams);

        TextView applyButton = buildExampleActionPill(
                activity, strings.javaScriptGuideExamplesApplyButton, true);
        applyButton.setOnClickListener(GboardTopRowSwipeUiSafety.click("GboardTopRowSwipeSlotActions setOnClickListener", view -> {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            showApplyExampleToSlotDialog(activity, host, example, strings);
        }));
        LinearLayout.LayoutParams applyParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        applyParams.setMarginStart(dp(activity, 8));
        actionRow.addView(applyButton, applyParams);

        card.addView(titleView);
        card.addView(summaryView);
        card.addView(codeScrollView);
        if (shouldCollapseCode) {
            card.addView(toggleButton);
        }
        card.addView(actionRow, actionRowParams);
        parent.addView(card, cardParams);
    }

    private static TextView buildExampleActionPill(Activity activity, String text,
            boolean primary) {
        boolean night = (activity.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        int fillColor;
        int strokeColor;
        int strokeWidth;
        int textColor;
        int rippleColor;
        if (primary) {
            fillColor = night ? 0xFF435174 : 0xFFD3E3FD;
            strokeColor = Color.TRANSPARENT;
            strokeWidth = 0;
            textColor = night ? 0xFFD6E2FF : 0xFF0842A0;
            rippleColor = night ? 0x33A8C7FA : 0x220B57D0;
        } else {
            fillColor = night ? 0xFF2A2E34 : 0xFFFFFFFF;
            strokeColor = night ? 0x29E2E2E6 : 0x1F44474E;
            strokeWidth = dp(activity, 1);
            textColor = night ? 0xFFE2E2E6 : 0xFF191C20;
            rippleColor = night ? 0x26A8C7FA : 0x170B57D0;
        }
        TextView pill = new TextView(activity);
        pill.setText(text);
        pill.setGravity(Gravity.CENTER);
        pill.setSingleLine(true);
        pill.setEllipsize(TextUtils.TruncateAt.END);
        pill.setTextColor(textColor);
        pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        pill.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        pill.setMinimumHeight(dp(activity, 40));
        pill.setPadding(dp(activity, 10), dp(activity, 8), dp(activity, 10), dp(activity, 8));
        pill.setClickable(true);
        pill.setBackground(pillRippleDrawable(
                fillColor, strokeColor, strokeWidth, dp(activity, 999), rippleColor));
        return pill;
    }

    static void showApplyExampleToSlotDialog(
            Activity activity,
            GboardPatchesSettingsContract.FeatureHost host,
            JavaScriptExampleSnippet example,
            GboardTopRowSwipeStrings strings) {
        if (activity == null || activity.isFinishing() || example == null) {
            return;
        }
        Context context = host != null && host.getContext() != null ? host.getContext() : activity;
        List<GboardTopRowSwipeSettings.ActionGroup> groups =
                GboardTopRowSwipeSettings.readGroups(context);
        List<GboardTopRowSwipeSettings.SlotText> allActions =
                GboardTopRowSwipeSettings.readActions(context);
        if (groups.isEmpty() || allActions.isEmpty()) {
            return;
        }
        boolean night = (activity.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        final String[] selectedGroupId = { groups.get(0).id };

        LinearLayout wrapper = new LinearLayout(activity);
        wrapper.setOrientation(LinearLayout.VERTICAL);

        LinearLayout chipsRow = new LinearLayout(activity);
        chipsRow.setOrientation(LinearLayout.HORIZONTAL);
        chipsRow.setGravity(Gravity.CENTER_VERTICAL);
        if (groups.size() > 1) {
            HorizontalScrollView chipsScroll = new HorizontalScrollView(activity);
            chipsScroll.setHorizontalScrollBarEnabled(false);
            chipsScroll.setHorizontalFadingEdgeEnabled(true);
            chipsScroll.setFadingEdgeLength(dp(activity, 16));
            chipsScroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
            chipsScroll.setClipToPadding(true);
            chipsScroll.setClipChildren(true);
            chipsScroll.setPadding(0, dp(activity, 8), 0, dp(activity, 4));
            chipsScroll.addView(chipsRow, new HorizontalScrollView.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout.LayoutParams chipsParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            chipsParams.setMarginStart(dp(activity, 24));
            chipsParams.setMarginEnd(dp(activity, 24));
            wrapper.addView(chipsScroll, chipsParams);
        }

        ScrollView listScroll = new ScrollView(activity);
        LinearLayout slotsContainer = new LinearLayout(activity);
        slotsContainer.setOrientation(LinearLayout.VERTICAL);
        slotsContainer.setPadding(dp(activity, 24), dp(activity, 8),
                dp(activity, 24), dp(activity, 12));
        listScroll.addView(slotsContainer, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        wrapper.addView(listScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        AlertDialog pickerDialog = new AlertDialog.Builder(activity)
                .setTitle(strings.javaScriptGuideExamplesApplyDialogTitle)
                .setView(wrapper)
                .setNegativeButton(strings.cancelButton, null)
                .create();

        Runnable[] renderHolder = new Runnable[1];
        renderHolder[0] = () -> {
            if (groups.size() > 1) {
                chipsRow.removeAllViews();
                int activeBg = night ? 0xFF435174 : 0xFFB6CCFE;
                int activeText = night ? 0xFFD6E2FF : 0xFF132A56;
                int inactiveBg = night ? 0xFF2A2E34 : 0xFFE3E7EE;
                int inactiveStroke = night ? 0x1FE2E2E6 : 0x1F44474E;
                int inactiveText = night ? 0xFFC4C6D0 : 0xFF44474E;
                int ripple = night ? 0x26A8C7FA : 0x170B57D0;
                for (int i = 0; i < groups.size(); i++) {
                    GboardTopRowSwipeSettings.ActionGroup group = groups.get(i);
                    int count = 0;
                    for (GboardTopRowSwipeSettings.SlotText action : allActions) {
                        if (action != null && group.id.equals(action.groupId)) {
                            count++;
                        }
                    }
                    boolean active = group.id.equals(selectedGroupId[0]);
                    TextView chip = new TextView(activity);
                    chip.setText(strings.groupDisplayName(group) + " (" + count + ")");
                    chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
                    chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                    chip.setSingleLine(true);
                    chip.setGravity(Gravity.CENTER);
                    chip.setTextColor(active ? activeText : inactiveText);
                    chip.setPadding(dp(activity, 14), dp(activity, 8),
                            dp(activity, 14), dp(activity, 8));
                    chip.setBackground(pillRippleDrawable(
                            active ? activeBg : inactiveBg,
                            active ? Color.TRANSPARENT : inactiveStroke,
                            active ? 0 : dp(activity, 1),
                            dp(activity, 999),
                            ripple));
                    chip.setOnClickListener(GboardTopRowSwipeUiSafety.click("GboardTopRowSwipeSlotActions setOnClickListener", v -> {
                        if (!group.id.equals(selectedGroupId[0])) {
                            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                            selectedGroupId[0] = group.id;
                            renderHolder[0].run();
                            listScroll.scrollTo(0, 0);
                        }
                    }));
                    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT);
                    if (i > 0) {
                        params.setMarginStart(dp(activity, 8));
                    }
                    chipsRow.addView(chip, params);
                }
            }

            slotsContainer.removeAllViews();
            int cardBg = night ? 0xFF1D2126 : 0xFFFFFFFF;
            int cardStroke = night ? 0x26E2E2E6 : 0x1F44474E;
            int titleColor = night ? 0xFFE2E2E6 : 0xFF191C20;
            int subColor = night ? 0xFFC4C6D0 : 0xFF44474E;
            int ripple = night ? 0x26A8C7FA : 0x170B57D0;

            int localIndex = 0;
            for (int globalIndex = 0; globalIndex < allActions.size(); globalIndex++) {
                GboardTopRowSwipeSettings.SlotText action = allActions.get(globalIndex);
                if (action == null || !selectedGroupId[0].equals(action.groupId)) {
                    continue;
                }
                final int capturedLocal = localIndex;
                final int capturedGlobal = globalIndex;
                final String slotTitle = strings.actionRowTitle(
                        capturedLocal, action.displayText, capturedGlobal);

                LinearLayout row = new LinearLayout(activity);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setPadding(dp(activity, 14), dp(activity, 12),
                        dp(activity, 14), dp(activity, 12));
                row.setClickable(true);
                row.setBackground(pillRippleDrawable(
                        cardBg, cardStroke, dp(activity, 1), dp(activity, 14), ripple));

                TextView rowTitle = new TextView(activity);
                rowTitle.setText(slotTitle);
                rowTitle.setTextColor(titleColor);
                rowTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
                rowTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                rowTitle.setSingleLine(true);
                rowTitle.setEllipsize(TextUtils.TruncateAt.END);
                row.addView(rowTitle);

                TextView rowSummary = new TextView(activity);
                rowSummary.setText(strings.slotSummary(action).replace('\n', ' '));
                rowSummary.setTextColor(subColor);
                rowSummary.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
                rowSummary.setMaxLines(2);
                rowSummary.setEllipsize(TextUtils.TruncateAt.END);
                LinearLayout.LayoutParams sumParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                sumParams.topMargin = dp(activity, 3);
                row.addView(rowSummary, sumParams);

                row.setOnClickListener(GboardTopRowSwipeUiSafety.click("GboardTopRowSwipeSlotActions setOnClickListener", v -> {
                    v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    new AlertDialog.Builder(activity)
                            .setTitle(strings.javaScriptGuideExamplesApplyConfirmTitle)
                            .setMessage(String.format(
                                    strings.javaScriptGuideExamplesApplyConfirmMessageFormat,
                                    example.title,
                                    slotTitle))
                            .setPositiveButton(strings.saveButton, GboardTopRowSwipeUiSafety.dialogClick("GboardTopRowSwipeSlotActions setPositiveButton", (confirmDlg, which) -> {
                                List<GboardTopRowSwipeSettings.SlotText> latest =
                                        GboardTopRowSwipeSettings.readActions(context);
                                List<GboardTopRowSwipeSettings.SlotText> updated =
                                        applyExampleToAction(
                                                latest, action.id, example.title, example.code);
                                GboardTopRowSwipeSettings.writeActions(context, updated);
                                safeRefresh(host);
                                Toast.makeText(
                                        activity,
                                        String.format(
                                                strings.javaScriptGuideExamplesAppliedFormat,
                                                example.title,
                                                slotTitle),
                                        Toast.LENGTH_SHORT).show();
                                pickerDialog.dismiss();
                            }))
                            .setNegativeButton(strings.cancelButton, null)
                            .show();
                }));

                LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                if (localIndex > 0) {
                    rowParams.topMargin = dp(activity, 8);
                }
                slotsContainer.addView(row, rowParams);
                localIndex++;
            }
            if (localIndex == 0) {
                TextView empty = new TextView(activity);
                empty.setText(strings.groupEmptyMessage);
                empty.setTextColor(subColor);
                empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
                empty.setGravity(Gravity.CENTER);
                empty.setPadding(dp(activity, 12), dp(activity, 24),
                        dp(activity, 12), dp(activity, 24));
                slotsContainer.addView(empty, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
        };

        renderHolder[0].run();
        pickerDialog.show();
    }

    static List<GboardTopRowSwipeSettings.SlotText> applyExampleToAction(
            List<GboardTopRowSwipeSettings.SlotText> actions,
            String targetActionId,
            String exampleTitle,
            String exampleCode) {
        if (actions == null || actions.isEmpty()) {
            return actions;
        }
        String safeTitle = exampleTitle != null && !exampleTitle.trim().isEmpty()
                ? exampleTitle.trim() : "JS";
        String safeCode = exampleCode != null ? exampleCode : "";
        List<GboardTopRowSwipeSettings.SlotText> updated =
                new ArrayList<GboardTopRowSwipeSettings.SlotText>(actions.size());
        for (GboardTopRowSwipeSettings.SlotText item : actions) {
            if (item != null && targetActionId != null && targetActionId.equals(item.id)) {
                updated.add(new GboardTopRowSwipeSettings.SlotText(
                        item.id,
                        item.groupId,
                        safeTitle,
                        safeTitle,
                        true,
                        safeCode,
                        item.timeoutMs > 0
                                ? item.timeoutMs : GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MS,
                        item.autoUseAllInput,
                        item.showInToolbar,
                        item.toolbarIcon,
                        item.toolbarLabel));
            } else {
                updated.add(item);
            }
        }
        return updated;
    }

    private static Drawable pillRippleDrawable(int fillColor, int strokeColor,
            int strokeWidthPx, int radiusPx, int rippleColor) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fillColor);
        shape.setCornerRadius(radiusPx);
        if (strokeWidthPx > 0 && strokeColor != Color.TRANSPARENT) {
            shape.setStroke(strokeWidthPx, strokeColor);
        }
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(radiusPx);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), shape, mask);
    }

    private static Button buildExampleCodeToggleButton(Activity activity,
            GboardTopRowSwipeStrings strings) {
        Button toggleButton = new Button(activity);
        toggleButton.setAllCaps(false);
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        buttonParams.topMargin = dp(activity, 8);
        toggleButton.setLayoutParams(buttonParams);
        return toggleButton;
    }

    private static void copyJavaScriptExampleToClipboard(Activity activity,
            JavaScriptExampleSnippet example,
            GboardTopRowSwipeStrings strings) {
        if (activity == null || example == null || strings == null) {
            return;
        }
        ClipboardManager clipboardManager = activity.getSystemService(ClipboardManager.class);
        if (clipboardManager == null) {
            Toast.makeText(activity, strings.javaScriptGuideExamplesClipboardUnavailable,
                    Toast.LENGTH_SHORT).show();
            return;
        }
        clipboardManager.setPrimaryClip(ClipData.newPlainText(example.title, example.code));
        Toast.makeText(activity,
                String.format(strings.javaScriptGuideExamplesCopiedFormat, example.title),
                Toast.LENGTH_SHORT).show();
    }

    static List<JavaScriptExampleSnippet> buildJavaScriptExamples(
            GboardTopRowSwipeStrings strings) {
        List<JavaScriptExampleSnippet> examples = new ArrayList<JavaScriptExampleSnippet>();
        examples.add(new JavaScriptExampleSnippet(
                GboardTopRowExamplesFeature.CATEGORY_BASICS,
                strings.javaScriptExampleHelloWorldTitle,
                strings.javaScriptExampleHelloWorldSummary,
                javaScriptExampleHelloWorld()));
        examples.add(new JavaScriptExampleSnippet(
                GboardTopRowExamplesFeature.CATEGORY_BASICS,
                strings.javaScriptExampleReturnInputTitle,
                strings.javaScriptExampleReturnInputSummary,
                javaScriptExampleReturnInput()));
        examples.add(new JavaScriptExampleSnippet(
                GboardTopRowExamplesFeature.CATEGORY_NETWORK,
                strings.javaScriptExampleIpTitle,
                strings.javaScriptExampleIpSummary,
                javaScriptExampleCurrentIp()));
        examples.add(new JavaScriptExampleSnippet(
                GboardTopRowExamplesFeature.CATEGORY_NETWORK,
                strings.javaScriptExampleOpenAiTitle,
                strings.javaScriptExampleOpenAiSummary,
                javaScriptExampleOpenAiResponses()));
        examples.add(new JavaScriptExampleSnippet(
                GboardTopRowExamplesFeature.CATEGORY_UTILS,
                strings.javaScriptExampleTimestampTitle,
                strings.javaScriptExampleTimestampSummary,
                javaScriptExampleTimestamp()));
        examples.add(new JavaScriptExampleSnippet(
                GboardTopRowExamplesFeature.CATEGORY_NETWORK,
                strings.javaScriptExampleUkTimeTitle,
                strings.javaScriptExampleUkTimeSummary,
                javaScriptExampleUkTime()));
        examples.add(new JavaScriptExampleSnippet(
                GboardTopRowExamplesFeature.CATEGORY_UTILS,
                strings.javaScriptExampleUnitConvertTitle,
                strings.javaScriptExampleUnitConvertSummary,
                javaScriptExampleUnitConversion()));
        examples.add(new JavaScriptExampleSnippet(
                GboardTopRowExamplesFeature.CATEGORY_HOST_APIS,
                strings.javaScriptExampleCleanClipboardTitle,
                strings.javaScriptExampleCleanClipboardSummary,
                javaScriptExampleCleanClipboard()));
        examples.add(new JavaScriptExampleSnippet(
                GboardTopRowExamplesFeature.CATEGORY_HOST_APIS,
                strings.javaScriptExampleCopyUpperTitle,
                strings.javaScriptExampleCopyUpperSummary,
                javaScriptExampleCopyUpper()));
        examples.add(new JavaScriptExampleSnippet(
                GboardTopRowExamplesFeature.CATEGORY_HOST_APIS,
                strings.javaScriptExampleSmartBracketsTitle,
                strings.javaScriptExampleSmartBracketsSummary,
                javaScriptExampleSmartBrackets()));
        examples.add(new JavaScriptExampleSnippet(
                GboardTopRowExamplesFeature.CATEGORY_HOST_APIS,
                strings.javaScriptExampleTextExpanderTitle,
                strings.javaScriptExampleTextExpanderSummary,
                javaScriptExampleTextExpander()));
        examples.add(new JavaScriptExampleSnippet(
                GboardTopRowExamplesFeature.CATEGORY_HOST_APIS,
                strings.javaScriptExampleCounterTitle,
                strings.javaScriptExampleCounterSummary,
                javaScriptExampleCounter()));
        examples.add(new JavaScriptExampleSnippet(
                GboardTopRowExamplesFeature.CATEGORY_HOST_APIS,
                strings.javaScriptExampleScratchpadTitle,
                strings.javaScriptExampleScratchpadSummary,
                javaScriptExampleScratchpad()));
        examples.add(new JavaScriptExampleSnippet(
                GboardTopRowExamplesFeature.CATEGORY_NETWORK,
                strings.javaScriptExampleWebhookPostTitle,
                strings.javaScriptExampleWebhookPostSummary,
                javaScriptExampleWebhookPost()));
        return examples;
    }

    private static String javaScriptExampleHelloWorld() {
        return "return \"Hello World!\";";
    }

    private static String javaScriptExampleReturnInput() {
        return "return input;";
    }

    private static String javaScriptExampleCurrentIp() {
        return "const response = JSON.parse(httpGet(\"https://api.ipify.org?format=json\"));\n"
                + "return response.ip || \"\";";
    }

    private static String javaScriptExampleOpenAiResponses() {
        return "const apiKey = \"REPLACE_WITH_OPENAI_API_KEY\";\n"
                + "if (apiKey === \"REPLACE_WITH_OPENAI_API_KEY\") {\n"
                + "  throw new Error(\"Set your OpenAI API key first.\");\n"
                + "}\n\n"
                + "const prompt = input && input.trim()\n"
                + "  ? \"Rewrite this more clearly:\\n\\n\" + input.trim()\n"
                + "  : \"Say hello from OpenAI.\";\n\n"
                + "const response = JSON.parse(httpRequest({\n"
                + "  method: \"POST\",\n"
                + "  url: \"https://api.openai.com/v1/responses\",\n"
                + "  headers: {\n"
                + "    \"Content-Type\": \"application/json\",\n"
                + "    \"Authorization\": \"Bearer \" + apiKey\n"
                + "  },\n"
                + "  body: JSON.stringify({\n"
                + "    model: \"gpt-5.5\",\n"
                + "    input: prompt\n"
                + "  })\n"
                + "}));\n\n"
                + "if (response.output_text) {\n"
                + "  return response.output_text;\n"
                + "}\n"
                + "const first = response.output && response.output[0];\n"
                + "const content = first && first.content && first.content[0];\n"
                + "return content && content.text ? content.text : \"\";";
    }

    private static String javaScriptExampleTimestamp() {
        return "return String(Date.now());";
    }

    private static String javaScriptExampleUkTime() {
        return "const response = JSON.parse(\n"
                + "  httpGet(\"https://timeapi.io/api/Time/current/zone?timeZone=Europe/London\")\n"
                + ");\n"
                + "const date = response.date || \"\";\n"
                + "const time = response.time || \"\";\n"
                + "return date && time ? (date + \" \" + time) : \"\";";
    }

    private static String javaScriptExampleUnitConversion() {
        return "function truncate(value, decimals) {\n"
                + "  const factor = Math.pow(10, decimals);\n"
                + "  return (value < 0 ? Math.ceil(value * factor) : Math.floor(value * factor)) / factor;\n"
                + "}\n\n"
                + "const text = input ? input.trim() : \"\";\n"
                + "let match = text.match(/^(-?\\d+(?:\\.\\d+)?)\\s*(lbs?)$/i);\n"
                + "if (match) {\n"
                + "  const pounds = Number(match[1]);\n"
                + "  const kg = truncate(pounds * 0.45359237, 2);\n"
                + "  return kg.toFixed(2) + \"kg\";\n"
                + "}\n\n"
                + "match = text.match(/^(-?\\d+(?:\\.\\d+)?)\\s*(kgs?)$/i);\n"
                + "if (match) {\n"
                + "  const kilograms = Number(match[1]);\n"
                + "  const lbs = truncate(kilograms / 0.45359237, 2);\n"
                + "  return lbs.toFixed(2) + \"lbs\";\n"
                + "}\n\n"
                + "match = text.match(/^(-?\\d+(?:\\.\\d+)?)\\s*°?\\s*F$/i);\n"
                + "if (match) {\n"
                + "  const fahrenheit = Number(match[1]);\n"
                + "  const celsius = truncate(((fahrenheit - 32) * 5) / 9, 1);\n"
                + "  return celsius.toFixed(1) + \"C\";\n"
                + "}\n\n"
                + "match = text.match(/^(-?\\d+(?:\\.\\d+)?)\\s*°?\\s*C$/i);\n"
                + "if (match) {\n"
                + "  const celsius = Number(match[1]);\n"
                + "  const fahrenheit = truncate((celsius * 9) / 5 + 32, 1);\n"
                + "  return fahrenheit.toFixed(1) + \"F\";\n"
                + "}\n\n"
                + "return text;";
    }

    private static String javaScriptExampleCleanClipboard() {
        return "const clip = getClipboard();\n"
                + "return clip ? clip.replace(/\\s+/g, \" \").trim() : \"\";";
    }

    private static String javaScriptExampleCopyUpper() {
        return "const text = input ? input.trim() : \"\";\n"
                + "if (!text) {\n"
                + "  return null;\n"
                + "}\n"
                + "setClipboard(text.toUpperCase());\n"
                + "return null;";
    }

    private static String javaScriptExampleSmartBrackets() {
        return "if (input) {\n"
                + "  return \"(\" + input + \")\";\n"
                + "}\n"
                + "commitText(\"()\");\n"
                + "moveCursor(-1);\n"
                + "return null;";
    }

    private static String javaScriptExampleTextExpander() {
        return "const dict = {\n"
                + "  btw: \"by the way\",\n"
                + "  omw: \"on my way\",\n"
                + "  shrug: \"¯\\\\_(ツ)_/¯\"\n"
                + "};\n"
                + "const before = getTextBeforeCursor(16);\n"
                + "const match = before.match(/([a-zA-Z]+)$/);\n"
                + "if (!match) return null;\n"
                + "const expanded = dict[match[1].toLowerCase()];\n"
                + "if (!expanded) return null;\n"
                + "deleteBeforeCursor(match[1].length);\n"
                + "return expanded;";
    }

    private static String javaScriptExampleCounter() {
        return "const next = Number(storage.get(\"counter\") || \"0\") + 1;\n"
                + "storage.set(\"counter\", String(next));\n"
                + "return \"#\" + next;";
    }

    private static String javaScriptExampleScratchpad() {
        return "const key = \"scratchpad\";\n"
                + "if (input && input.trim()) {\n"
                + "  storage.set(key, input.trim());\n"
                + "  return null;\n"
                + "}\n"
                + "return storage.get(key) || \"\";";
    }

    private static String javaScriptExampleWebhookPost() {
        return "const text = (input && input.trim()) || getClipboard().trim();\n"
                + "if (!text) {\n"
                + "  throw new Error(\"No input or clipboard text.\");\n"
                + "}\n"
                + "httpPost(\n"
                + "  \"https://httpbin.org/post\",\n"
                + "  JSON.stringify({ text: text, sentAt: Date.now() })\n"
                + ");\n"
                + "return null;";
    }

    static final class JavaScriptExampleSnippet {
        final String category;
        final String title;
        final String summary;
        final String code;

        JavaScriptExampleSnippet(String category, String title, String summary, String code) {
            this.category = category != null ? category : GboardTopRowExamplesFeature.CATEGORY_BASICS;
            this.title = title != null ? title : "";
            this.summary = summary != null ? summary : "";
            this.code = code != null ? code : "";
        }

        int codeLineCount() {
            if (code.isEmpty()) {
                return 0;
            }
            int count = 1;
            for (int index = 0; index < code.length(); index++) {
                if (code.charAt(index) == '\n') {
                    count++;
                }
            }
            return count;
        }
    }

    private static void showGlobalJavaScriptDialog(Activity activity,
            Context context,
            GboardPatchesSettingsContract.FeatureHost host,
            String initialValue,
            GboardTopRowSwipeStrings strings) {
        EditText input = new EditText(activity);
        input.setHint(strings.globalJavaScriptHint);
        input.setSingleLine(false);
        input.setMinLines(8);
        input.setMaxLines(16);
        input.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setTypeface(Typeface.SANS_SERIF);
        input.setHorizontallyScrolling(true);
        input.setHorizontalScrollBarEnabled(true);
        input.setVerticalScrollBarEnabled(true);
        input.setText(initialValue != null ? initialValue : "");
        input.setSelectAllOnFocus(false);
        input.setSelection(input.getText().length());
        input.setTextIsSelectable(true);
        KeyListener editableKeyListener = input.getKeyListener();
        int editableInputType = input.getInputType();
        TextView lockButton = buildEditorLockButton(activity);
        final boolean[] locked = { true };
        input.setOnFocusChangeListener((view, hasFocus) -> {
            if (hasFocus && !locked[0]) {
                showSoftInputForEditor(input, false);
            }
        });
        input.setOnClickListener(GboardTopRowSwipeUiSafety.click("GboardTopRowSwipeSlotActions setOnClickListener", view -> {
            if (!locked[0]) {
                showSoftInputForEditor(input, false);
            }
        }));

        Runnable applyLockState = () -> applyEditorLockedState(
                input,
                editableKeyListener,
                editableInputType,
                locked[0],
                lockButton,
                strings);
        lockButton.setOnClickListener(GboardTopRowSwipeUiSafety.click("GboardTopRowSwipeSlotActions setOnClickListener", view -> {
            locked[0] = !locked[0];
            applyLockState.run();
        }));
        applyLockState.run();

        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, 0, 0, 0);
        content.addView(buildEditorToolbar(activity, lockButton),
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        inputParams.topMargin = dp(activity, 8);
        content.addView(input, inputParams);

        ScrollView scrollView = new ScrollView(activity);
        scrollView.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(strings.globalJavaScriptTitle)
                .setView(scrollView)
                .setPositiveButton(strings.saveButton, null)
                .setNegativeButton(strings.cancelButton, null)
                .setNeutralButton(strings.clearButton, null)
                .create();
        dialog.setOnShowListener(GboardTopRowSwipeUiSafety.show("GboardTopRowSwipeSlotActions setOnShowListener", ignored -> {
            if (dialog.getWindow() != null) {
                dialog.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(GboardTopRowSwipeUiSafety.click("GboardTopRowSwipeSlotActions setOnClickListener", view -> {
                GboardTopRowSwipeSettings.writeGlobalJavaScript(context,
                        input.getText() != null ? input.getText().toString() : "");
                safeRefresh(host);
                dialog.dismiss();
            }));
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(GboardTopRowSwipeUiSafety.click("GboardTopRowSwipeSlotActions setOnClickListener", view -> {
                input.setText("");
                if (input.getText() != null) {
                    input.setSelection(0);
                }
            }));
        }));
        dialog.show();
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

        EditText responseBodyLimitInput = buildNumberInput(activity,
                Integer.toString(limits.responseBodyLimitBytes / 1024),
                strings.javaScriptRuntimeResponseBodyLimitHint);
        EditText timeoutMaxInput = buildNumberInput(activity,
                Integer.toString(limits.timeoutMaxMs),
                strings.javaScriptRuntimeTimeoutMaxHint);
        EditText memoryLimitInput = buildNumberInput(activity,
                Integer.toString(limits.memoryLimitBytes / (1024 * 1024)),
                strings.javaScriptRuntimeMemoryLimitHint);
        EditText maxStackInput = buildNumberInput(activity,
                Integer.toString(limits.maxStackBytes / 1024),
                strings.javaScriptRuntimeMaxStackHint);
        EditText storageLimitInput = buildNumberInput(activity,
                Integer.toString(limits.storageLimitBytes / 1024),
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

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(strings.javaScriptRuntimeLimitsDialogTitle)
                .setView(scrollView)
                .setPositiveButton(strings.saveButton, null)
                .setNegativeButton(strings.cancelButton, null)
                .create();
        dialog.setOnShowListener(GboardTopRowSwipeUiSafety.show("GboardTopRowSwipeSlotActions setOnShowListener", ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(GboardTopRowSwipeUiSafety.click("GboardTopRowSwipeSlotActions setOnClickListener", view -> {
                    try {
                        GboardTopRowSwipeSettings.JavaScriptRuntimeLimits edited =
                                new GboardTopRowSwipeSettings.JavaScriptRuntimeLimits(
                                        multiplySaturating(parsePositiveInt(responseBodyLimitInput), 1024L),
                                        parsePositiveInt(timeoutMaxInput),
                                        multiplySaturating(parsePositiveInt(memoryLimitInput), 1024L * 1024L),
                                        multiplySaturating(parsePositiveInt(maxStackInput), 1024L),
                                        multiplySaturating(parsePositiveInt(storageLimitInput), 1024L));
                        GboardTopRowSwipeSettings.writeJavaScriptRuntimeLimits(context, edited);
                        safeRefresh(host);
                        dialog.dismiss();
                    } catch (IllegalArgumentException exception) {
                        Toast.makeText(activity, strings.javaScriptRuntimeDialogError,
                                Toast.LENGTH_SHORT).show();
                    }
                }))));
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
            labels[index] = strings.groupDisplayName(group) + " (" + count + ")";
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                .setTitle(strings.manageGroupsTitle)
                .setItems(labels, GboardTopRowSwipeUiSafety.dialogClick("GboardTopRowSwipeSlotActions setItems", (dialog, which) -> {
                    if (which >= 0 && which < groups.size()) {
                        showEditGroupDialog(activity, context, host, strings, groups.get(which));
                    }
                }))
                .setNegativeButton(strings.closeButton, null);
        if (groups.size() < GboardTopRowSwipeSettings.MAX_GROUP_COUNT) {
            builder.setPositiveButton(strings.groupAddButton,
                    GboardTopRowSwipeUiSafety.dialogClick("GboardTopRowSwipeSlotActions setPositiveButton", (d, w) -> showAddGroupDialog(activity, context, host, strings)));
        }
        if (groups.size() > 1) {
            builder.setNeutralButton(strings.groupReorderButton,
                    GboardTopRowSwipeUiSafety.dialogClick("GboardTopRowSwipeSlotActions setNeutralButton", (d, w) -> showReorderGroupsDialog(activity, context, host, strings)));
        }
        builder.show();
    }

    interface GroupCreatedCallback {
        void onCreated(String newGroupId);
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
                    if (updated.size() < GboardTopRowSwipeSettings.MAX_GROUP_COUNT) {
                        String newId = GboardTopRowSwipeSettings.nextGroupId(updated);
                        updated.add(new GboardTopRowSwipeSettings.ActionGroup(newId, name));
                        GboardTopRowSwipeSettings.writeGroups(context, updated);
                        if (createdCallback != null) {
                            createdCallback.onCreated(newId);
                        }
                        safeRefresh(host);
                    }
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
        input.setText(strings.groupDisplayName(group));
        input.setSelection(input.getText().length());
        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(activity, 20), dp(activity, 12), dp(activity, 20), 0);
        container.addView(input);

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
                                    group.id, name));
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
                    LinkedHashMap<String, String> latest = GboardTopRowSwipeStorage.parseJson(
                            GboardTopRowSwipeSettings.readJavaScriptStorageJson(context));
                    latest.remove(originalKey);
                    GboardTopRowSwipeSettings.writeJavaScriptStorageJson(
                            context, GboardTopRowSwipeStorage.serializeJson(latest));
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
                    LinkedHashMap<String, String> latest = GboardTopRowSwipeStorage.parseJson(
                            GboardTopRowSwipeSettings.readJavaScriptStorageJson(context));
                    int limitBytes = GboardTopRowSwipeSettings.readJavaScriptRuntimeLimits(context)
                            .storageLimitBytes;
                    GboardTopRowSwipeStorage.EditResult result =
                            GboardTopRowSwipeStorage.editEntry(latest, originalKey,
                                    keyInput.getText().toString(),
                                    valueInput.getText().toString(), limitBytes);
                    if (result != GboardTopRowSwipeStorage.EditResult.SAVED) {
                        String error = result == GboardTopRowSwipeStorage.EditResult.DUPLICATE_KEY
                                ? strings.javaScriptStorageKeyExists
                                : result == GboardTopRowSwipeStorage.EditResult.OVER_LIMIT
                                        ? strings.javaScriptStorageLimitError
                                        : strings.javaScriptStorageKeyError;
                        Toast.makeText(activity, error, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    GboardTopRowSwipeSettings.writeJavaScriptStorageJson(
                            context, GboardTopRowSwipeStorage.serializeJson(latest));
                    safeRefresh(host);
                    dialog.dismiss();
                    showJavaScriptStorageDialog(activity, context, host, strings);
                }))));
        GboardTopRowSwipeUiSafety.run("GboardTopRowSwipeSlotActions storage open", dialog::show);
    }

    private static LinearLayout buildEditorToolbar(Context context, TextView lockButton) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        row.addView(lockButton, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private static TextView buildEditorLockButton(Context context) {
        TextView button = new TextView(context);
        button.setTextSize(13f);
        button.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        int horizontalPadding = dp(context, 12);
        int verticalPadding = dp(context, 8);
        button.setPadding(horizontalPadding, verticalPadding, horizontalPadding, verticalPadding);
        button.setClickable(true);
        button.setFocusable(false);
        button.setFocusableInTouchMode(false);
        return button;
    }

    private static TextView buildLabel(Context context, String text) {
        TextView label = new TextView(context);
        label.setText(text);
        label.setTextSize(14f);
        return label;
    }

    private static EditText buildNumberInput(Context context, String value, String hint) {
        EditText input = new EditText(context);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText(value != null ? value : "");
        input.setHint(hint);
        input.setSingleLine(true);
        return input;
    }

    private static int multiplySaturating(int value, long multiplier) {
        long product = (long) value * multiplier;
        if (product >= Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        if (product <= Integer.MIN_VALUE) {
            return Integer.MIN_VALUE;
        }
        return (int) product;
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

    private static void applyEditorLockedState(EditText input,
            KeyListener editableKeyListener,
            int editableInputType,
            boolean locked,
            TextView lockButton,
            GboardTopRowSwipeStrings strings) {
        if (input == null || lockButton == null || strings == null) {
            return;
        }
        if (locked) {
            input.setKeyListener(null);
            input.setCursorVisible(false);
            input.setFocusable(true);
            input.setFocusableInTouchMode(true);
            input.setClickable(true);
            input.setLongClickable(true);
            input.setShowSoftInputOnFocus(false);
            hideSoftInputForEditor(input);
            input.clearFocus();
            lockButton.setText("\uD83D\uDD12 " + strings.editorLockedState);
            return;
        }
        input.setKeyListener(editableKeyListener);
        input.setInputType(editableInputType);
        input.setCursorVisible(true);
        input.setFocusable(true);
        input.setFocusableInTouchMode(true);
        input.setClickable(true);
        input.setLongClickable(true);
        input.setShowSoftInputOnFocus(true);
        lockButton.setText("\uD83D\uDD13 " + strings.editorUnlockedState);
        showSoftInputForEditor(input, true);
    }

    private static void showSoftInputForEditor(EditText input, boolean moveCursorToEnd) {
        if (input == null) {
            return;
        }
        input.requestFocusFromTouch();
        input.requestFocus();
        input.post(() -> {
            input.requestFocusFromTouch();
            input.requestFocus();
            InputMethodManager inputMethodManager = (InputMethodManager)
                    input.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (inputMethodManager != null) {
                inputMethodManager.restartInput(input);
                inputMethodManager.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
            }
            if (moveCursorToEnd && input.getText() != null) {
                input.setSelection(input.getText().length());
            }
        });
    }

    private static void hideSoftInputForEditor(EditText input) {
        if (input == null) {
            return;
        }
        InputMethodManager inputMethodManager = (InputMethodManager)
                input.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (inputMethodManager != null) {
            inputMethodManager.hideSoftInputFromWindow(input.getWindowToken(), 0);
        }
    }

    private static GradientDrawable roundedCardBackground(int fillColor, int strokeColor,
            int strokeWidthPx, int radiusPx) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(fillColor);
        drawable.setCornerRadius(radiusPx);
        if (strokeWidthPx > 0) {
            drawable.setStroke(strokeWidthPx, strokeColor);
        }
        return drawable;
    }

    static final class ExampleCardPalette {
        final int cardBackground;
        final int cardStroke;
        final int titleColor;
        final int summaryColor;
        final int codeBackground;
        final int codeStroke;
        final int codeColor;

        private ExampleCardPalette(int cardBackground, int cardStroke, int titleColor,
                int summaryColor, int codeBackground, int codeStroke, int codeColor) {
            this.cardBackground = cardBackground;
            this.cardStroke = cardStroke;
            this.titleColor = titleColor;
            this.summaryColor = summaryColor;
            this.codeBackground = codeBackground;
            this.codeStroke = codeStroke;
            this.codeColor = codeColor;
        }

        static ExampleCardPalette from(Context context) {
            boolean night = context != null
                    && context.getResources() != null
                    && (context.getResources().getConfiguration().uiMode
                    & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            return forNightMode(night);
        }

        static ExampleCardPalette forNightMode(boolean night) {
            if (night) {
                return new ExampleCardPalette(
                        0xFF25282E,
                        0xFF393E46,
                        0xFFF5F7FA,
                        0xFFB8C0CC,
                        0xFF191C20,
                        0xFF393E46,
                        0xFFE6EDF3);
            }
            return new ExampleCardPalette(
                    0xFFF1F3F4,
                    0xFFDADCE0,
                    0xFF202124,
                    0xFF5F6368,
                    0xFFFFFFFF,
                    0xFFDADCE0,
                    0xFF1F2328);
        }
    }

    private static int dp(Context context, int value) {
        float density = context != null && context.getResources() != null
                ? context.getResources().getDisplayMetrics().density : 1f;
        return Math.round(value * density);
    }

    private static int parsePositiveInt(EditText input) {
        if (input == null || input.getText() == null) {
            throw new IllegalArgumentException("Missing numeric input");
        }
        String rawValue = input.getText().toString().trim();
        if (rawValue.isEmpty()) {
            throw new IllegalArgumentException("Blank numeric input");
        }
        try {
            int parsed = Integer.parseInt(rawValue);
            if (parsed <= 0) {
                throw new IllegalArgumentException("Non-positive numeric input");
            }
            return parsed;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Invalid numeric input", exception);
        }
    }
}
