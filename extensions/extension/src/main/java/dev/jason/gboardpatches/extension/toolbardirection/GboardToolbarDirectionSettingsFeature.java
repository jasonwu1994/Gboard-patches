package dev.jason.gboardpatches.extension.toolbardirection;

import android.content.Context;
import android.util.Log;
import java.util.Arrays;
import java.util.Collections;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardPatchesFeatureAvailability;
import dev.jason.gboardpatches.extension.settings.GboardPatchesIcons;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

public final class GboardToolbarDirectionSettingsFeature
        implements GboardPatchesSettingsContract.Feature {
    private final String title;
    private final String summary;
    private final String entrySummary;
    private final String enabledTitle;
    private final String enabledSummary;
    private final String directionTitle;
    private final String directionSummary;
    private final String steadyTitle;
    private final String steadySummary;
    private final String ltrLabel;
    private final String rtlLabel;
    private final String badge;
    private final String section;
    private final String errorTitle;
    private final String errorSummary;

    public GboardToolbarDirectionSettingsFeature(Context context) {
        title = text(context, R.string.gboard_patches_fixed_toolbar_direction_title);
        summary = text(context, R.string.gboard_patches_fixed_toolbar_direction_summary);
        entrySummary = text(context, R.string.gboard_patches_fixed_toolbar_direction_entry_summary);
        enabledTitle = text(context, R.string.gboard_patches_fixed_toolbar_direction_enabled_title);
        enabledSummary = text(context,
                R.string.gboard_patches_fixed_toolbar_direction_enabled_summary);
        directionTitle = text(context,
                R.string.gboard_patches_fixed_toolbar_direction_value_title);
        directionSummary = text(context,
                R.string.gboard_patches_fixed_toolbar_direction_value_summary);
        steadyTitle = text(context,
                R.string.gboard_patches_fixed_toolbar_direction_steady_title);
        steadySummary = text(context,
                R.string.gboard_patches_fixed_toolbar_direction_steady_summary);
        ltrLabel = text(context, R.string.gboard_patches_fixed_toolbar_direction_ltr);
        rtlLabel = text(context, R.string.gboard_patches_fixed_toolbar_direction_rtl);
        badge = text(context, R.string.gboard_patches_header_badge);
        section = text(context, R.string.gboard_patches_flag_patch_section_feature);
        errorTitle = text(context, R.string.gboard_patches_flag_patch_error_title);
        errorSummary = text(context, R.string.gboard_patches_flag_patch_error_summary);
    }

    @Override public String getEntryTitle() { return title; }
    @Override public String getEntrySummary() { return entrySummary; }
    @Override public int getEntryIcon() { return GboardPatchesIcons.KEYBOARD_FILLED; }
    @Override public String getEntryTone() { return "green"; }

    @Override public boolean isAvailable(Context context) {
        return GboardPatchesFeatureAvailability.hasFeature(context,
                GboardPatchesFeatureAvailability.FEATURE_FIXED_TOOLBAR_DIRECTION);
    }

    @Override public GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host) {
        try {
            Context context = host == null ? null : host.getContext();
            if (context == null) return unavailableScreen();
            GboardToolbarDirectionSettings.Snapshot snapshot =
                    GboardToolbarDirectionSettings.read(context);
            boolean available = snapshot != null;
            boolean enabled = available && snapshot.enabled;
            boolean steady = available && snapshot.steadyInsets;
            String direction = available
                    ? snapshot.direction : GboardToolbarDirectionSettings.DEFAULT_DIRECTION;
            String directionLabel = GboardToolbarDirectionSettings.DIRECTION_RTL.equals(direction)
                    ? rtlLabel : ltrLabel;
            return new GboardPatchesSettingsContract.Screen(title, badge, title, summary,
                    Collections.emptyList(),
                    Collections.singletonList(new GboardPatchesSettingsContract.Section(section,
                            Arrays.asList(
                                    new GboardPatchesSettingsContract.ToggleRow(
                                            enabledTitle, enabledSummary, available, enabled,
                                            value -> {
                                                GboardToolbarDirectionSettings.writeEnabled(
                                                        context, value);
                                                GboardPatchesSettingsContract.refresh(host);
                                            }),
                                    new GboardPatchesSettingsContract.SelectorRow(
                                            directionTitle, directionSummary, directionLabel,
                                            enabled,
                                            () -> GboardPatchesSettingsContract.showChoiceDialog(
                                                    host, directionTitle,
                                                    new String[] {ltrLabel, rtlLabel},
                                                    new String[] {
                                                            GboardToolbarDirectionSettings
                                                                    .DIRECTION_LTR,
                                                            GboardToolbarDirectionSettings
                                                                    .DIRECTION_RTL
                                                    },
                                                    direction, null, null,
                                                    selected -> {
                                                        GboardToolbarDirectionSettings
                                                                .writeDirection(context, selected);
                                                        GboardPatchesSettingsContract.refresh(host);
                                                    })),
                                    new GboardPatchesSettingsContract.ToggleRow(
                                            steadyTitle, steadySummary, available, steady,
                                            value -> {
                                                GboardToolbarDirectionSettings.writeSteadyInsets(
                                                        context, value);
                                                GboardPatchesSettingsContract.refresh(host);
                                            })))),
                    GboardPatchesSettingsContract.RefreshPolicy.none(),
                    GboardPatchesSettingsContract.PanelStyle.FLAT);
        } catch (Throwable unavailable) {
            try { Log.w("GboardPatches", "Failed to render fixed toolbar direction settings",
                    unavailable); }
            catch (Throwable ignored) { /* The unavailable screen remains the fallback. */ }
            return unavailableScreen();
        }
    }

    private GboardPatchesSettingsContract.Screen unavailableScreen() {
        return new GboardPatchesSettingsContract.Screen(title, badge, title, summary,
                Collections.singletonList(new GboardPatchesSettingsContract.StatusBlock(
                        errorTitle, errorSummary, GboardPatchesSettingsContract.StatusTone.WARNING)),
                Collections.emptyList());
    }

    private static String text(Context context, int id) {
        return GboardSettingsText.get(context, id);
    }
}
