package dev.jason.gboardpatches.extension.hidelongpressaccents;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import java.util.Collections;
import java.util.List;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardPatchesFeatureAvailability;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

/**
 * Settings screen for hiding accented Latin letter variants in long-press popups.
 */
public final class GboardHideLongPressAccentsSettingsFeature
        implements GboardPatchesSettingsContract.Feature {
    private static final String TAG = "GboardPatches";

    private final Context context;

    public GboardHideLongPressAccentsSettingsFeature(Context context) {
        this.context = context;
    }

    @Override
    public String getEntryTitle() {
        return text(R.string.gboard_patches_hide_long_press_accents_title);
    }

    @Override
    public String getEntrySummary() {
        return text(R.string.gboard_patches_hide_long_press_accents_entry_summary);
    }

    @Override
    public boolean isAvailable(Context host) {
        return GboardPatchesFeatureAvailability.hasFeature(
                host, GboardPatchesFeatureAvailability.FEATURE_HIDE_LONG_PRESS_ACCENTS);
    }

    @Override
    public GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host) {
        Context owner = null;
        SharedPreferences preferences = null;
        boolean checked = false;
        try {
            owner = host == null ? null : host.getContext();
            preferences = owner == null ? null : GboardPatchesSettings.preferencesOrNull(owner);
            checked = GboardHideLongPressAccentsSettings.enabled(preferences);
        } catch (Throwable error) {
            logWarningSafely("Unable to read Hide Long-Press Accents setting", error);
            preferences = null;
            checked = false;
        }
        final SharedPreferences targetPreferences = preferences;
        GboardPatchesSettingsContract.Row toggle = new GboardPatchesSettingsContract.ToggleRow(
                getEntryTitle(),
                "",
                targetPreferences != null,
                checked,
                enabled -> {
                    if (targetPreferences == null) {
                        return;
                    }
                    try {
                        targetPreferences.edit()
                                .putBoolean(GboardHideLongPressAccentsSettings.ENABLED, enabled)
                                .commit();
                    } catch (Throwable error) {
                        logWarningSafely("Unable to save Hide Long-Press Accents setting", error);
                    }
                }).setMasterToggle(true);
        return new GboardPatchesSettingsContract.Screen(
                getEntryTitle(),
                text(R.string.gboard_patches_header_badge),
                getEntryTitle(),
                text(R.string.gboard_patches_hide_long_press_accents_summary),
                Collections.emptyList(),
                List.of(new GboardPatchesSettingsContract.Section(
                        getEntryTitle(), List.of(toggle))));
    }

    private String text(int id) {
        return GboardSettingsText.get(context, id);
    }

    private static void logWarningSafely(String message, Throwable error) {
        try {
            Log.w(TAG, message, error);
        } catch (Throwable ignored) {
            // Best-effort diagnostics; settings rendering and toggle writes must stay fail-safe.
        }
    }
}
