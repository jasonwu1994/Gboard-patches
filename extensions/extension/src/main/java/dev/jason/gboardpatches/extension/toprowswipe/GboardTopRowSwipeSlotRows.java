package dev.jason.gboardpatches.extension.toprowswipe;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSlotActions.ExportSlotsAction;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSlotActions.ImportSlotsAction;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSlotActions.OpenQuickJsDocsAction;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSlotActions.ShowGlobalJavaScriptEditorAction;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSlotActions.ShowJavaScriptGuideDialogAction;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSlotActions.ShowJavaScriptRuntimeLimitsAction;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSlotActions.ShowJavaScriptStorageDialogAction;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSlotActions.ShowPanelColumnsSelectorAction;
import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;

final class GboardTopRowSwipeSlotRows {
    private static final String PREVIEW_IMAGE_TOOLBAR_PANEL =
            "settings-previews/keyboard/gboard_top_row_toolbar_panel_preview.png";
    private static final GboardTopRowSwipeStrings DEFAULT_STRINGS =
            GboardTopRowSwipeStrings.from(null);

    private GboardTopRowSwipeSlotRows() {
    }

    static List<GboardPatchesSettingsContract.Row> buildGeneralRows(
            Context context,
            GboardPatchesSettingsContract.FeatureHost host,
            GboardTopRowSwipeStrings strings,
            boolean enabled,
            List<GboardTopRowSwipeSettings.ActionGroup> groups,
            List<GboardTopRowSwipeSettings.SlotText> slots,
            GboardTopRowSwipeActionsFeature actionsFeature) {
        List<GboardPatchesSettingsContract.Row> generalRows =
                new ArrayList<GboardPatchesSettingsContract.Row>();
        generalRows.add(new GboardPatchesSettingsContract.ToggleRow(
                strings.enabledTitle,
                strings.enabledSummary,
                true,
                enabled,
                value -> GboardTopRowSwipeSettings.writeEnabled(context, value)));
        int actionCount = slots != null ? slots.size() : 0;
        int groupCount = groups != null && !groups.isEmpty() ? groups.size() : 1;
        GboardTopRowSwipeActionsFeature targetFeature = actionsFeature != null
                ? actionsFeature
                : new GboardTopRowSwipeActionsFeature(host != null ? host.getContext() : null);
        generalRows.add(new GboardPatchesSettingsContract.NavigationRow(
                strings.manageActionsTitle,
                strings.manageActionsSummary(actionCount, groupCount),
                Integer.toString(actionCount),
                enabled,
                () -> GboardPatchesSettingsContract.openFeature(host, targetFeature)));
        return generalRows;
    }

    static List<GboardPatchesSettingsContract.Row> buildFloatingPanelRows(
            Context context,
            GboardPatchesSettingsContract.FeatureHost host,
            GboardTopRowSwipeStrings strings,
            boolean enabled,
            boolean toolbarPanelEnabled,
            boolean panelAutoClose,
            int panelColumns) {
        List<GboardPatchesSettingsContract.Row> panelRows =
                new ArrayList<GboardPatchesSettingsContract.Row>();
        panelRows.add(new GboardPatchesSettingsContract.ToggleRow(
                strings.toolbarPanelTitle,
                strings.toolbarPanelSummary,
                enabled,
                toolbarPanelEnabled,
                value -> GboardTopRowSwipeSettings.writeToolbarPanelEnabled(context, value),
                buildToolbarPanelPreview(strings))
                .setRestartRequired(
                        GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_TOOLBAR_PANEL_ENABLED));
        panelRows.add(new GboardPatchesSettingsContract.ToggleRow(
                strings.panelAutoCloseTitle,
                strings.panelAutoCloseSummary,
                enabled && toolbarPanelEnabled,
                panelAutoClose,
                value -> GboardTopRowSwipeSettings.writePanelAutoClose(context, value)));
        panelRows.add(new GboardPatchesSettingsContract.SelectorRow(
                strings.panelColumnsTitle,
                strings.panelColumnsSummary,
                strings.panelColumnsOption(panelColumns),
                enabled && toolbarPanelEnabled,
                new ShowPanelColumnsSelectorAction(host, panelColumns, strings)));
        return panelRows;
    }

    static List<GboardPatchesSettingsContract.Row> buildJavaScriptRows(
            Context context,
            GboardPatchesSettingsContract.FeatureHost host,
            GboardTopRowSwipeStrings strings,
            boolean subordinateRowsEnabled,
            QuickJsGlobals globals, QuickJsGlobalManager globalScripts,
            GboardTopRowSwipeSettings.JavaScriptRuntimeLimits javaScriptRuntimeLimits,
            String javaScriptStorageJson) {
        List<GboardPatchesSettingsContract.Row> javaScriptRows =
                new ArrayList<GboardPatchesSettingsContract.Row>();
        javaScriptRows.add(new GboardPatchesSettingsContract.NavigationRow(
                strings.globalJavaScriptTitle,
                strings.globalJavaScriptSummary(globals),
                subordinateRowsEnabled,
                () -> GboardPatchesSettingsContract.openFeature(host, globalScripts)));
        javaScriptRows.add(new GboardPatchesSettingsContract.SelectorRow(
                strings.javaScriptRuntimeLimitsTitle,
                strings.javaScriptRuntimeLimitsSummary,
                "",
                subordinateRowsEnabled,
                new ShowJavaScriptRuntimeLimitsAction(host, javaScriptRuntimeLimits,
                        strings)));
        Map<String, String> storageMap = GboardTopRowSwipeStorage.parseJson(javaScriptStorageJson);
        int usedBytes = GboardTopRowSwipeStorage.measureUsedBytes(storageMap);
        int limitBytes = javaScriptRuntimeLimits != null
                ? javaScriptRuntimeLimits.storageLimitBytes
                : GboardTopRowSwipeSettings.DEFAULT_STORAGE_LIMIT_BYTES;
        javaScriptRows.add(new GboardPatchesSettingsContract.CommandRow(
                strings.javaScriptStorageTitle,
                strings.javaScriptStorageSummary(storageMap.size(), usedBytes, limitBytes),
                subordinateRowsEnabled,
                new ShowJavaScriptStorageDialogAction(host, strings)));
        javaScriptRows.add(new GboardPatchesSettingsContract.ToggleRow(
                strings.debugErrorsTitle,
                strings.debugErrorsSummary,
                subordinateRowsEnabled,
                GboardTopRowSwipeSettingsStore.readDebugErrors(context),
                value -> GboardTopRowSwipeSettingsStore.writeDebugErrors(context, value)));
        javaScriptRows.add(new GboardPatchesSettingsContract.CommandRow(
                strings.errorsTitle, strings.errorsSummary, subordinateRowsEnabled,
                () -> QuickJsErrorHistoryDialog.show(context,
                        id -> GboardTopRowSwipeSettingsStore.readGlobals(
                                GboardTopRowSwipeSettings.preferences(context)).find(id) != null,
                        id -> new ShowGlobalJavaScriptEditorAction(host, strings).open(id))));
        return javaScriptRows;
    }

    static List<GboardPatchesSettingsContract.Row> buildTransferRows(
            GboardPatchesSettingsContract.FeatureHost host,
            GboardTopRowSwipeStrings strings,
            boolean subordinateRowsEnabled) {
        List<GboardPatchesSettingsContract.Row> transferRows =
                new ArrayList<GboardPatchesSettingsContract.Row>();
        transferRows.add(new GboardPatchesSettingsContract.CommandRow(
                strings.exportTitle,
                strings.exportSummary,
                subordinateRowsEnabled,
                new ExportSlotsAction(host, strings)));
        transferRows.add(new GboardPatchesSettingsContract.CommandRow(
                strings.importTitle,
                strings.importSummary,
                subordinateRowsEnabled,
                new ImportSlotsAction(host, strings)));
        Context context = host != null ? host.getContext() : null;
        String title = GboardSettingsText.get(context, R.string.gboard_snippets_limits_title);
        String summary = GboardSettingsText.get(context, R.string.gboard_snippets_limits_summary);
        String description = summary + "\n\n" + GboardSettingsText.get(context,
                R.string.gboard_snippets_limits_details) + "\n\n"
                + "format = " + GboardTopRowSwipeSettingsImportExport.EXPORT_FORMAT_VALUE
                + "\nversion = " + GboardTopRowSwipeSettingsImportExport.EXPORT_VERSION_VALUE
                + "\nactions = [] / [{…}, …]"
                + "\n\nglobalScripts[].id = [a-zA-Z0-9_-]{1,64}"
                + "\nglobalScripts[].name = 1–80 (UTF-16)"
                + "\n\njavaScriptRuntimeLimits\n1–2147483647 (ms / B)";
        transferRows.add(new GboardPatchesSettingsContract.CommandRow(title, summary, true,
                new ShowJavaScriptGuideDialogAction(host, title, description, strings)));
        return transferRows;
    }

    static List<GboardPatchesSettingsContract.Row> buildGuideRows(
            GboardPatchesSettingsContract.FeatureHost host,
            GboardTopRowSwipeStrings strings) {
        Context ctx = host != null ? host.getContext() : null;
        return buildGuideRows(
                host,
                strings,
                new GboardTopRowHostApiDocsFeature(ctx),
                new GboardTopRowExamplesFeature(ctx));
    }

    static List<GboardPatchesSettingsContract.Row> buildGuideRows(
            GboardPatchesSettingsContract.FeatureHost host,
            GboardTopRowSwipeStrings strings,
            GboardTopRowHostApiDocsFeature hostApiDocsFeature,
            GboardTopRowExamplesFeature examplesFeature) {
        Context ctx = host != null ? host.getContext() : null;
        GboardTopRowHostApiDocsFeature docsTarget = hostApiDocsFeature != null
                ? hostApiDocsFeature
                : new GboardTopRowHostApiDocsFeature(ctx);
        GboardTopRowExamplesFeature examplesTarget = examplesFeature != null
                ? examplesFeature
                : new GboardTopRowExamplesFeature(ctx);
        List<GboardPatchesSettingsContract.Row> guideRows =
                new ArrayList<GboardPatchesSettingsContract.Row>();
        guideRows.add(new GboardPatchesSettingsContract.NavigationRow(
                strings.javaScriptGuideExamplesTitle,
                GboardTopRowExamplesFeature.guideSummary(ctx, strings),
                true,
                () -> GboardPatchesSettingsContract.openFeature(host, examplesTarget)));
        guideRows.add(new GboardPatchesSettingsContract.NavigationRow(
                strings.javaScriptGuideHttpTitle,
                GboardTopRowHostApiDocsFeature.guideSummary(strings),
                true,
                () -> GboardPatchesSettingsContract.openFeature(host, docsTarget)));
        guideRows.add(new GboardPatchesSettingsContract.CommandRow(
                strings.javaScriptGuideExecutionTitle,
                strings.javaScriptGuideExecutionSummary,
                true,
                new ShowJavaScriptGuideDialogAction(host,
                        strings.javaScriptGuideExecutionTitle,
                        strings.javaScriptGuideExecutionDialogMessage,
                        strings)));
        guideRows.add(new GboardPatchesSettingsContract.CommandRow(
                strings.javaScriptGuideReturnTitle,
                strings.javaScriptGuideReturnSummary,
                true,
                new ShowJavaScriptGuideDialogAction(host,
                        strings.javaScriptGuideReturnTitle,
                        strings.javaScriptGuideReturnDialogMessage,
                        strings)));
        guideRows.add(new GboardPatchesSettingsContract.CommandRow(
                strings.javaScriptGuideLimitsTitle,
                strings.javaScriptGuideLimitsSummary,
                true,
                new ShowJavaScriptGuideDialogAction(host,
                        strings.javaScriptGuideLimitsTitle,
                        strings.javaScriptGuideLimitsDialogMessage,
                        strings)));
        guideRows.add(new GboardPatchesSettingsContract.CommandRow(
                strings.javaScriptGuideDocsTitle,
                strings.javaScriptGuideDocsSummary,
                true,
                new OpenQuickJsDocsAction(host)));
        return guideRows;
    }

    static String slotSummary(GboardTopRowSwipeSettings.SlotText slot) {
        return DEFAULT_STRINGS.slotSummary(slot);
    }

    private static GboardPatchesSettingsContract.PreviewSpec buildToolbarPanelPreview(
            GboardTopRowSwipeStrings strings) {
        return new GboardPatchesSettingsContract.PreviewSpec(
                strings.toolbarPanelTitle,
                "",
                new GboardPatchesSettingsContract.PreviewImage(
                        PREVIEW_IMAGE_TOOLBAR_PANEL,
                        ""));
    }
}
