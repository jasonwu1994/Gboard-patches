package dev.jason.gboardpatches.extension.hidelongpressaccents;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import java.util.Collections;
import java.util.List;
import java.util.Set;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardPatchesFeatureAvailability;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

/**
 * Settings screen for hiding accented Latin letter variants in long-press popups,
 * with an optional custom keep list and common language presets.
 */
public final class GboardHideLongPressAccentsSettingsFeature
        implements GboardPatchesSettingsContract.Feature {
    private static final String TAG = "GboardPatches";
    private static final int PRESET_PREVIEW_MAX_CHARS = 24;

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
        GboardHideLongPressAccentsSettings.Snapshot snapshot =
                GboardHideLongPressAccentsSettings.Snapshot.DISABLED;
        try {
            owner = host == null ? null : host.getContext();
            preferences = owner == null ? null : GboardPatchesSettings.preferencesOrNull(owner);
            snapshot = GboardHideLongPressAccentsSettings.snapshot(preferences);
        } catch (Throwable error) {
            logWarningSafely("Unable to read Hide Long-Press Accents setting", error);
            preferences = null;
            snapshot = GboardHideLongPressAccentsSettings.Snapshot.DISABLED;
        }
        final SharedPreferences targetPreferences = preferences;
        final boolean isEnabled = snapshot.enabled;
        final String currentKept = snapshot.keptChars;
        final Set<String> currentKeptKeys =
                GboardHideLongPressAccentsPolicy.parseKeptKeys(currentKept);

        GboardPatchesSettingsContract.Row toggle = new GboardPatchesSettingsContract.ToggleRow(
                getEntryTitle(),
                "",
                targetPreferences != null,
                isEnabled,
                enabled -> {
                    if (targetPreferences == null) {
                        return;
                    }
                    try {
                        targetPreferences.edit()
                                .putBoolean(GboardHideLongPressAccentsSettings.ENABLED, enabled)
                                .commit();
                        GboardPatchesSettingsContract.refresh(host);
                    } catch (Throwable error) {
                        logWarningSafely("Unable to save Hide Long-Press Accents setting", error);
                    }
                }).setMasterToggle(true);

        String keptSummary = currentKept.isEmpty()
                ? text(R.string.gboard_patches_hide_long_press_accents_kept_none)
                : GboardHideLongPressAccentsPolicy.formatKeptCharsForDisplay(currentKept);
        GboardPatchesSettingsContract.Row keptCharsRow = new GboardPatchesSettingsContract.ActionRow(
                text(R.string.gboard_patches_hide_long_press_accents_kept_title),
                keptSummary,
                targetPreferences != null && isEnabled,
                () -> {
                    try {
                        GboardPatchesSettingsContract.showTextInputDialog(
                                host,
                                text(R.string.gboard_patches_hide_long_press_accents_kept_title),
                                "",
                                currentKept,
                                rawInput -> {
                                    try {
                                        saveKeptCharsSafely(
                                                targetPreferences,
                                                host,
                                                GboardHideLongPressAccentsPolicy.normalizeKeptChars(
                                                        rawInput));
                                    } catch (Throwable error) {
                                        logWarningSafely(
                                                "Unable to save kept accented letters setting",
                                                error);
                                    }
                                });
                    } catch (Throwable error) {
                        logWarningSafely("Unable to open kept accented letters dialog", error);
                    }
                });

        GboardPatchesSettingsContract.Row presetsRow = new GboardPatchesSettingsContract.ActionRow(
                text(R.string.gboard_patches_hide_long_press_accents_presets_title),
                text(R.string.gboard_patches_hide_long_press_accents_presets_summary),
                targetPreferences != null && isEnabled,
                () -> {
                    try {
                        openPresetsDialog(host, targetPreferences, currentKeptKeys);
                    } catch (Throwable error) {
                        logWarningSafely("Unable to open language presets dialog", error);
                    }
                });

        return new GboardPatchesSettingsContract.Screen(
                getEntryTitle(),
                text(R.string.gboard_patches_header_badge),
                getEntryTitle(),
                text(R.string.gboard_patches_hide_long_press_accents_summary),
                Collections.emptyList(),
                List.of(new GboardPatchesSettingsContract.Section(
                        getEntryTitle(), List.of(toggle, keptCharsRow, presetsRow))));
    }

    private void openPresetsDialog(
            GboardPatchesSettingsContract.FeatureHost host,
            SharedPreferences targetPreferences,
            Set<String> currentKeptKeys) {
        List<GboardHideLongPressAccentsPolicy.LanguagePreset> presets =
                GboardHideLongPressAccentsPolicy.LANGUAGE_PRESETS;
        String[] labels = new String[presets.size()];
        String[] values = new String[presets.size()];
        boolean[] selected = new boolean[presets.size()];
        for (int index = 0; index < presets.size(); index++) {
            GboardHideLongPressAccentsPolicy.LanguagePreset preset = presets.get(index);
            labels[index] = formatPresetLabel(preset);
            values[index] = preset.id;
            selected[index] = GboardHideLongPressAccentsPolicy.isPresetSelected(
                    preset, currentKeptKeys);
        }
        GboardPatchesSettingsContract.showMultiChoiceDialog(
                host,
                text(R.string.gboard_patches_hide_long_press_accents_presets_title),
                labels,
                values,
                selected,
                text(R.string.gboard_patches_hide_long_press_accents_presets_apply),
                chosenIds -> {
                    try {
                        saveKeptCharsSafely(
                                targetPreferences,
                                host,
                                GboardHideLongPressAccentsPolicy.mergePresetIds(chosenIds));
                    } catch (Throwable error) {
                        logWarningSafely("Unable to save kept accented letters setting", error);
                    }
                });
    }

    private static String formatPresetLabel(
            GboardHideLongPressAccentsPolicy.LanguagePreset preset) {
        String formatted = GboardHideLongPressAccentsPolicy.formatKeptCharsForDisplay(preset.chars);
        if (formatted.length() > PRESET_PREVIEW_MAX_CHARS) {
            int cut = formatted.lastIndexOf(' ', PRESET_PREVIEW_MAX_CHARS);
            formatted = (cut > 0 ? formatted.substring(0, cut) : formatted) + " …";
        }
        return preset.label + "\n" + formatted;
    }

    private static void saveKeptCharsSafely(
            SharedPreferences targetPreferences,
            GboardPatchesSettingsContract.FeatureHost host,
            String normalized) {
        if (targetPreferences == null) {
            return;
        }
        try {
            targetPreferences.edit()
                    .putString(GboardHideLongPressAccentsSettings.KEPT_CHARS, normalized)
                    .commit();
            GboardPatchesSettingsContract.refresh(host);
        } catch (Throwable error) {
            logWarningSafely("Unable to save kept accented letters setting", error);
        }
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
