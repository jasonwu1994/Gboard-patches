package dev.jason.gboardpatches.extension.secondtoolbar;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardPatchesFeatureAvailability;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

/**
 * Settings screen for the persistent Second Toolbar Row feature.
 */
public final class GboardSecondToolbarSettingsFeature
        implements GboardPatchesSettingsContract.Feature {
    private final String entryTitle;
    private final String entrySummary;
    private final String headerBadge;

    public GboardSecondToolbarSettingsFeature(Context context) {
        this.entryTitle = GboardSettingsText.get(
                context, R.string.gboard_patches_second_toolbar_title);
        this.entrySummary = GboardSettingsText.get(
                context, R.string.gboard_patches_second_toolbar_summary);
        this.headerBadge = GboardSettingsText.get(context, R.string.gboard_patches_header_badge);
    }

    @Override
    public String getEntryTitle() {
        return entryTitle;
    }

    @Override
    public String getEntrySummary() {
        return entrySummary;
    }

    @Override
    public boolean isAvailable(Context context) {
        return GboardPatchesFeatureAvailability.hasFeature(
                context,
                GboardPatchesFeatureAvailability.FEATURE_SECOND_TOOLBAR);
    }

    @Override
    public GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host) {
        if (host == null || host.getContext() == null) {
            return new GboardPatchesSettingsContract.Screen(
                    entryTitle, headerBadge, entryTitle, entrySummary, Collections.emptyList());
        }
        Context context = host.getContext();
        SharedPreferences preferences = GboardPatchesSettings.preferencesOrNull(context);
        GboardSecondToolbarSettings.ensureDefaults(preferences);
        GboardSecondToolbarSettings.Snapshot snapshot =
                GboardSecondToolbarSettings.read(preferences);

        String posAboveLabel = GboardSettingsText.get(
                context, R.string.gboard_patches_second_toolbar_position_above);
        String posBelowLabel = GboardSettingsText.get(
                context, R.string.gboard_patches_second_toolbar_position_below);
        String currentPositionLabel = snapshot.positionAbove ? posAboveLabel : posBelowLabel;

        boolean configureEnabled = snapshot.enabled || snapshot.toolbarToggleEnabled;
        List<GboardPatchesSettingsContract.Row> rows = Arrays.asList(
                new GboardPatchesSettingsContract.ToggleRow(
                        GboardSettingsText.get(
                                context, R.string.gboard_patches_second_toolbar_enabled_title),
                        "",
                        true,
                        snapshot.enabled,
                        value -> {
                            GboardSecondToolbarSettings.writeEnabled(context, value);
                            GboardPatchesSettingsContract.refresh(host);
                        }),
                new GboardPatchesSettingsContract.ToggleRow(
                        GboardSettingsText.get(
                                context, R.string.gboard_patches_second_toolbar_toggle_ap_title),
                        GboardSettingsText.get(
                                context, R.string.gboard_patches_second_toolbar_toggle_ap_summary),
                        true,
                        snapshot.toolbarToggleEnabled,
                        value -> {
                            GboardSecondToolbarSettings.writeToolbarToggleEnabled(context, value);
                            GboardPatchesSettingsContract.refresh(host);
                        }).setRestartRequired(
                        GboardSecondToolbarConfig.PREF_KEY_TOOLBAR_TOGGLE_ENABLED),
                new GboardPatchesSettingsContract.NavigationRow(
                        GboardSettingsText.get(
                                context, R.string.gboard_patches_second_toolbar_edit_buttons_title),
                        "",
                        String.valueOf(snapshot.selectedTokens.size()),
                        configureEnabled,
                        () -> {
                            if (context instanceof Activity activity) {
                                GboardSecondToolbarEditorDialog.show(
                                        activity,
                                        snapshot.selectedTokens,
                                        snapshot.catalog,
                                        updatedTokens -> {
                                            GboardSecondToolbarSettings.writeSelectedTokens(
                                                    context, updatedTokens);
                                            GboardPatchesSettingsContract.refresh(host);
                                        });
                            }
                        }),
                new GboardPatchesSettingsContract.SelectorRow(
                        GboardSettingsText.get(
                                context, R.string.gboard_patches_second_toolbar_position_title),
                        GboardSettingsText.get(
                                context, R.string.gboard_patches_second_toolbar_position_summary),
                        currentPositionLabel,
                        configureEnabled,
                        () -> GboardPatchesSettingsContract.showChoiceDialog(
                                host,
                                GboardSettingsText.get(
                                        context, R.string.gboard_patches_second_toolbar_position_title),
                                new String[] {posAboveLabel, posBelowLabel},
                                new String[] {
                                        GboardSecondToolbarConfig.POSITION_ABOVE,
                                        GboardSecondToolbarConfig.POSITION_BELOW
                                },
                                snapshot.position,
                                null,
                                null,
                                selected -> {
                                    GboardSecondToolbarSettings.writePosition(context, selected);
                                    GboardPatchesSettingsContract.refresh(host);
                                })));

        return new GboardPatchesSettingsContract.Screen(
                entryTitle,
                headerBadge,
                entryTitle,
                entrySummary,
                Collections.emptyList(),
                Collections.singletonList(
                        new GboardPatchesSettingsContract.Section(
                                GboardSettingsText.get(
                                        context, R.string.gboard_patches_second_toolbar_section),
                                rows)));
    }
}
