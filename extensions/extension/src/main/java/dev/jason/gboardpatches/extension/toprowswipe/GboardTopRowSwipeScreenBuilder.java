package dev.jason.gboardpatches.extension.toprowswipe;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;

final class GboardTopRowSwipeScreenBuilder {
    private static final String TAG = "GboardPatches";

    private GboardTopRowSwipeScreenBuilder() {
    }

    static GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host) {
        Context ctx = host != null ? host.getContext() : null;
        return buildScreen(
                host,
                new GboardTopRowSwipeActionsFeature(ctx),
                new GboardTopRowHostApiDocsFeature(ctx),
                new GboardTopRowExamplesFeature(ctx));
    }

    static GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host,
            GboardTopRowSwipeActionsFeature actionsFeature) {
        Context ctx = host != null ? host.getContext() : null;
        return buildScreen(
                host,
                actionsFeature,
                new GboardTopRowHostApiDocsFeature(ctx),
                new GboardTopRowExamplesFeature(ctx));
    }

    static GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host,
            GboardTopRowSwipeActionsFeature actionsFeature,
            GboardTopRowHostApiDocsFeature hostApiDocsFeature) {
        Context ctx = host != null ? host.getContext() : null;
        return buildScreen(
                host,
                actionsFeature,
                hostApiDocsFeature,
                new GboardTopRowExamplesFeature(ctx));
    }

    static GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host,
            GboardTopRowSwipeActionsFeature actionsFeature,
            GboardTopRowHostApiDocsFeature hostApiDocsFeature,
            GboardTopRowExamplesFeature examplesFeature) {
        Context context = host == null ? null : host.getContext();
        return buildScreen(host, actionsFeature, hostApiDocsFeature, examplesFeature,
                GboardTopRowSwipeSlotActions.globalScriptsPage(GboardTopRowSwipeStrings.from(context)));
    }

    static GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host,
            GboardTopRowSwipeActionsFeature actionsFeature,
            GboardTopRowHostApiDocsFeature hostApiDocsFeature,
            GboardTopRowExamplesFeature examplesFeature,
            QuickJsGlobalManager globalScripts) {
        Context context = host != null ? host.getContext() : null;
        GboardTopRowSwipeStrings strings = GboardTopRowSwipeStrings.from(context);
        try {
            if (context == null) {
                return buildErrorScreen(strings);
            }
            GboardTopRowSwipeSettings.ensureDefaults(context);
            SharedPreferences preferences = GboardTopRowSwipeSettings.preferences(context);

            boolean enabled = GboardTopRowSwipeSettings.readEnabled(preferences);
            boolean toolbarPanelEnabled =
                    GboardTopRowSwipeSettings.readToolbarPanelEnabled(preferences);
            boolean panelAutoClose =
                    GboardTopRowSwipeSettings.readPanelAutoClose(preferences);
            int panelColumns =
                    GboardTopRowSwipeSettings.readPanelColumns(preferences);
            QuickJsGlobals globals = GboardTopRowSwipeSettingsStore.readGlobals(preferences);
            GboardTopRowSwipeSettings.JavaScriptRuntimeLimits javaScriptRuntimeLimits =
                    GboardTopRowSwipeSettings.readJavaScriptRuntimeLimits(preferences);
            String javaScriptStorageJson =
                    GboardTopRowSwipeSettings.readJavaScriptStorageJson(preferences);
            List<GboardTopRowSwipeSettings.ActionGroup> groups =
                    GboardTopRowSwipeSettings.readGroups(preferences);
            List<GboardTopRowSwipeSettings.SlotText> slots =
                    GboardTopRowSwipeSettings.readActions(preferences);
            boolean subordinateRowsEnabled = enabled;

            List<GboardPatchesSettingsContract.Row> generalRows =
                    GboardTopRowSwipeSlotRows.buildGeneralRows(
                            context,
                            host,
                            strings,
                            enabled,
                            groups,
                            slots,
                            actionsFeature);
            List<GboardPatchesSettingsContract.Row> floatingPanelRows =
                    GboardTopRowSwipeSlotRows.buildFloatingPanelRows(
                            context,
                            host,
                            strings,
                            enabled,
                            toolbarPanelEnabled,
                            panelAutoClose,
                            panelColumns);
            List<GboardPatchesSettingsContract.Row> javaScriptRows =
                    GboardTopRowSwipeSlotRows.buildJavaScriptRows(
                            context,
                            host,
                            strings,
                            subordinateRowsEnabled,
                            globals, globalScripts,
                            javaScriptRuntimeLimits,
                            javaScriptStorageJson);
            List<GboardPatchesSettingsContract.Row> transferRows =
                    GboardTopRowSwipeSlotRows.buildTransferRows(
                            host,
                            strings,
                            subordinateRowsEnabled);
            List<GboardPatchesSettingsContract.Row> guideRows =
                    GboardTopRowSwipeSlotRows.buildGuideRows(
                            host, strings, hostApiDocsFeature, examplesFeature);

            return new GboardPatchesSettingsContract.Screen(
                    strings.entryTitle,
                    strings.headerBadge,
                    strings.entryTitle,
                    strings.headerSummary,
                    Collections.emptyList(),
                    Arrays.asList(
                            new GboardPatchesSettingsContract.Section(
                                    strings.sectionGeneral,
                                    generalRows),
                            new GboardPatchesSettingsContract.Section(
                                    strings.sectionFloatingPanel,
                                    floatingPanelRows),
                            new GboardPatchesSettingsContract.Section(
                                    strings.sectionJavaScript,
                                    javaScriptRows),
                            new GboardPatchesSettingsContract.Section(
                                    strings.sectionTransfer,
                                    transferRows),
                            new GboardPatchesSettingsContract.Section(
                                    strings.sectionJavaScriptGuide,
                                    null,
                                    GboardPatchesSettingsContract.SectionStyle.DEFAULT,
                                    guideRows)),
                    GboardPatchesSettingsContract.RefreshPolicy.none(),
                    GboardPatchesSettingsContract.PanelStyle.FLAT);
        } catch (Throwable throwable) {
            Log.w(TAG, "Failed to render Top Row Swipe settings screen", throwable);
            return buildErrorScreen(strings);
        }
    }

    static GboardPatchesSettingsContract.Screen buildErrorScreen(
            GboardTopRowSwipeStrings strings) {
        List<GboardPatchesSettingsContract.StatusBlock> statusBlocks =
                new ArrayList<GboardPatchesSettingsContract.StatusBlock>();
        statusBlocks.add(new GboardPatchesSettingsContract.StatusBlock(
                strings.errorTitle,
                strings.errorSummary,
                GboardPatchesSettingsContract.StatusTone.WARNING));
        return new GboardPatchesSettingsContract.Screen(
                strings.entryTitle,
                strings.headerBadge,
                strings.entryTitle,
                strings.headerSummary,
                statusBlocks,
                Collections.emptyList());
    }
}
