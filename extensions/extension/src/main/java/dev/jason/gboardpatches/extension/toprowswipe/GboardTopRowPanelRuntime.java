package dev.jason.gboardpatches.extension.toprowswipe;

import android.content.Context;
import android.content.Intent;
import android.inputmethodservice.InputMethodService;
import android.util.Log;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.keyboard.GboardKeyboardToolsSettingsGroupFeature;
import dev.jason.gboardpatches.extension.settings.GboardPatchesFeatureAvailability;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsActivity;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

/**
 * In-process lifecycle and host adapter for the Snippets & Scripts floating toolbar panel.
 */
public final class GboardTopRowPanelRuntime {
    private static final String TAG = "GboardPatches";

    private static final GboardTopRowFloatingPanelRuntime.PanelHost PANEL_HOST =
            new GboardTopRowFloatingPanelRuntime.PanelHost() {
                @Override
                public GboardTopRowFloatingPanelRuntime.PanelState loadPanelState(Context context) {
                    try {
                        if (context == null || !GboardPatchesFeatureAvailability.hasFeature(
                                context, GboardPatchesFeatureAvailability.FEATURE_TOP_ROW_SWIPE)) {
                            return new GboardTopRowFloatingPanelRuntime.PanelState(
                                    false, true, List.of());
                        }
                        GboardTopRowSwipeSettings.RuntimeSettings snapshot =
                                GboardTopRowSwipeSettings.readStrictRuntimeSettings(context);
                        if (snapshot == null || !snapshot.available
                                || !snapshot.enabled || !snapshot.toolbarPanelEnabled) {
                            return new GboardTopRowFloatingPanelRuntime.PanelState(
                                    false, true, List.of());
                        }
                        String defaultGroupLabel = GboardSettingsText.packagedOrDefault(
                                context, R.string.gboard_patches_top_row_default_group_name, "Default");
                        String emptyGroupMessage = GboardSettingsText.packagedOrDefault(
                                context, R.string.gboard_patches_top_row_group_empty,
                                "No actions in this group");
                        List<GboardTopRowFloatingPanelRuntime.GroupEntry> groupEntries =
                                new ArrayList<>();
                        if (snapshot.groups != null) {
                            for (GboardTopRowSwipeSettings.ActionGroup group : snapshot.groups) {
                                if (group == null) {
                                    continue;
                                }
                                String label = group.name != null && !group.name.trim().isEmpty()
                                        ? group.name.trim()
                                        : (GboardTopRowSwipeSettings.DEFAULT_GROUP_ID.equals(group.id)
                                                ? defaultGroupLabel : group.id);
                                groupEntries.add(new GboardTopRowFloatingPanelRuntime.GroupEntry(
                                        group.id, label, group.columns));
                            }
                        }
                        List<GboardTopRowFloatingPanelRuntime.SlotEntry> entries = new ArrayList<>();
                        if (snapshot.actions != null) {
                            for (int index = 0; index < snapshot.actions.size(); index++) {
                                GboardTopRowSwipeSettings.SlotText action = snapshot.actions.get(index);
                                if (action == null) {
                                    continue;
                                }
                                entries.add(new GboardTopRowFloatingPanelRuntime.SlotEntry(
                                        index,
                                        action.groupId,
                                        action.displayText,
                                        action.commitText,
                                        action.isJavaScript,
                                        action.scriptText,
                                        action.timeoutMs,
                                        action.autoUseAllInput));
                            }
                        }
                        if (entries.isEmpty()) {
                            return new GboardTopRowFloatingPanelRuntime.PanelState(
                                    false, true, List.of());
                        }
                        return new GboardTopRowFloatingPanelRuntime.PanelState(
                                true,
                                snapshot.panelAutoClose,
                                snapshot.panelColumns,
                                groupEntries,
                                entries,
                                emptyGroupMessage);
                    } catch (Throwable failure) {
                        logWarningSafely("Failed to load Snippets & Scripts panel state", failure);
                        return new GboardTopRowFloatingPanelRuntime.PanelState(
                                false, true, List.of());
                    }
                }

                @Override
                public void executeJavaScriptSlot(
                        InputMethodService service,
                        Context context,
                        int slotIndex,
                        GboardTopRowFloatingPanelRuntime.SlotEntry slot) {
                    try {
                        if (slot == null || !slot.isJavaScript) {
                            return;
                        }
                        GboardQuickJsFeature.QuickJsSlotConfig config =
                                new GboardQuickJsFeature.QuickJsSlotConfig(
                                        slotIndex,
                                        slot.scriptText,
                                        slot.timeoutMs,
                                        slot.autoUseAllInput, slot.displayText);
                        GboardQuickJsFeature.consumePanelScript(
                                context != null ? context : service,
                                service,
                                config);
                    } catch (Throwable failure) {
                        logWarningSafely("Failed to execute Snippets & Scripts JS slot", failure);
                    }
                }

                @Override
                public void setPanelAutoClose(Context context, boolean autoClose) {
                    try {
                        if (context == null) {
                            return;
                        }
                        GboardTopRowSwipeSettings.writePanelAutoClose(context, autoClose);
                    } catch (Throwable failure) {
                        logWarningSafely("Failed to persist panel auto-close setting", failure);
                    }
                }

                @Override
                public void openSettings(Context context) {
                    if (context == null) {
                        return;
                    }
                    try {
                        Intent intent = new Intent();
                        intent.setClassName(
                                context.getPackageName(),
                                GboardPatchesSettingsActivity.class.getName());
                        intent.putStringArrayListExtra(
                                GboardPatchesSettingsActivity.EXTRA_NAVIGATION_PATH,
                                new ArrayList<>(Arrays.asList(
                                        GboardKeyboardToolsSettingsGroupFeature.class.getName(),
                                        GboardTopRowSwipeSettingsFeature.class.getName())));
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                                | Intent.FLAG_ACTIVITY_CLEAR_TOP
                                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                        context.startActivity(intent);
                    } catch (Throwable failure) {
                        logWarningSafely("Failed to open Snippets & Scripts settings", failure);
                    }
                }
            };

    private GboardTopRowPanelRuntime() {
    }

    public static void ensurePanelHostInstalled() {
        try {
            GboardTopRowFloatingPanelRuntime.setPanelHost(PANEL_HOST);
            GboardScriptUndoStack.setStateChangedListener(
                    GboardTopRowFloatingPanelRuntime::refreshUndoButton);
        } catch (Throwable failure) {
            logWarningSafely("Failed to register Snippets & Scripts panel host", failure);
        }
    }

    static GboardTopRowSwipeSettings.RuntimeSettings readActiveRuntimeSettings(Context context) {
        try {
            if (context == null || !GboardPatchesFeatureAvailability.hasFeature(
                    context, GboardPatchesFeatureAvailability.FEATURE_TOP_ROW_SWIPE)) {
                return null;
            }
            GboardTopRowSwipeSettings.RuntimeSettings snapshot =
                    GboardTopRowSwipeSettings.readStrictRuntimeSettings(context);
            return snapshot != null && snapshot.available && snapshot.enabled ? snapshot : null;
        } catch (Throwable failure) {
            logWarningSafely("Failed to read Snippets & Scripts runtime settings", failure);
            return null;
        }
    }

    public static boolean isToolbarPanelEnabled(Context context) {
        GboardTopRowSwipeSettings.RuntimeSettings snapshot = readActiveRuntimeSettings(context);
        return snapshot != null && snapshot.toolbarPanelEnabled;
    }

    public static void start(Object service) {
        try {
            ensurePanelHostInstalled();
            GboardTopRowFloatingPanelRuntime.onInputViewStarted(service);
            GboardQuickJsFeature.dismissErrorDetails();
        } catch (Throwable failure) {
            logWarningSafely("Snippets & Scripts start hook failed", failure);
        }
    }

    public static void end() {
        try {
            GboardTopRowFloatingPanelRuntime.onSessionEnded();
            GboardQuickJsFeature.dismissErrorDetails();
        } catch (Throwable failure) {
            logWarningSafely("Snippets & Scripts end hook failed", failure);
        }
    }

    private static void logWarningSafely(String message, Throwable failure) {
        try {
            Log.w(TAG, message, failure);
        } catch (Throwable ignored) {
        }
    }
}
