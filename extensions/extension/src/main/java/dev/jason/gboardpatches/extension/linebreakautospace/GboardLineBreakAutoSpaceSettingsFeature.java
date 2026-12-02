package dev.jason.gboardpatches.extension.linebreakautospace;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import java.util.List;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardPatchesFeatureAvailability;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

public final class GboardLineBreakAutoSpaceSettingsFeature
        implements GboardPatchesSettingsContract.Feature {
    private final Context context;

    public GboardLineBreakAutoSpaceSettingsFeature(Context context) {
        this.context = context;
    }

    @Override public String getEntryTitle() {
        return text(R.string.gboard_patches_line_break_auto_space_title);
    }

    @Override public String getEntrySummary() {
        return text(R.string.gboard_patches_line_break_auto_space_entry_summary);
    }

    @Override public boolean isAvailable(Context host) {
        return GboardPatchesFeatureAvailability.hasFeature(host,
                GboardPatchesFeatureAvailability.FEATURE_LINE_BREAK_AUTO_SPACE);
    }

    @Override public GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host) {
        try {
            return buildSettingsScreen(host);
        } catch (Throwable failure) {
            try {
                Log.w("GboardPatches", "Failed to render line break auto-space settings", failure);
            } catch (Throwable ignored) {
                // The warning screen below is still returned.
            }
            return new GboardPatchesSettingsContract.Screen(
                    getEntryTitle(), text(R.string.gboard_patches_header_badge), getEntryTitle(),
                    text(R.string.gboard_patches_line_break_auto_space_summary),
                    List.of(new GboardPatchesSettingsContract.StatusBlock(
                            text(R.string.gboard_patches_flag_patch_error_title),
                            text(R.string.gboard_patches_flag_patch_error_summary),
                            GboardPatchesSettingsContract.StatusTone.WARNING)), List.of());
        }
    }

    private GboardPatchesSettingsContract.Screen buildSettingsScreen(
            GboardPatchesSettingsContract.FeatureHost host) {
        Context owner = host.getContext();
        SharedPreferences preferences = GboardPatchesSettings.preferencesOrNull(owner);
        var toggle = new GboardPatchesSettingsContract.ToggleRow(
                getEntryTitle(), "", preferences != null,
                GboardLineBreakAutoSpaceSettings.enabled(preferences),
                value -> write(preferences, value))
                .setRestartRequired(GboardLineBreakAutoSpaceSettings.ENABLED)
                .setMasterToggle(true);
        return new GboardPatchesSettingsContract.Screen(
                getEntryTitle(), text(R.string.gboard_patches_header_badge), getEntryTitle(),
                text(R.string.gboard_patches_line_break_auto_space_summary), List.of(),
                List.of(new GboardPatchesSettingsContract.Section(
                        text(R.string.gboard_patches_flag_patch_section_feature), List.of(toggle))),
                GboardPatchesSettingsContract.RefreshPolicy.none(),
                GboardPatchesSettingsContract.PanelStyle.FLAT);
    }

    @SuppressLint("ApplySharedPref")
    private static void write(SharedPreferences preferences, boolean value) {
        if (preferences == null || !preferences.edit()
                .putBoolean(GboardLineBreakAutoSpaceSettings.ENABLED, value).commit()) {
            throw new IllegalStateException("Unable to save line break auto-space");
        }
    }

    private String text(int id) {
        return GboardSettingsText.get(context, id);
    }
}
