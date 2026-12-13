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
    static final int SLIDER_SYNC_PRIMARY_VALUE = GboardSecondToolbarConfig.MIN_VISIBLE_COUNT - 1;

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

        String alignLeftLabel = GboardSettingsText.get(
                context, R.string.gboard_patches_second_toolbar_alignment_left);
        String alignCenterLabel = GboardSettingsText.get(
                context, R.string.gboard_patches_second_toolbar_alignment_center);
        String alignEvenLabel = GboardSettingsText.get(
                context, R.string.gboard_patches_second_toolbar_alignment_even);
        String currentAlignmentLabel = alignmentLabel(
                snapshot.alignment, alignLeftLabel, alignCenterLabel, alignEvenLabel);

        String resetLabel = GboardSettingsText.get(
                context, R.string.gboard_patches_second_toolbar_editor_reset);

        boolean configureEnabled = snapshot.enabled || snapshot.toolbarToggleEnabled;
        List<GboardPatchesSettingsContract.Row> generalRows = Arrays.asList(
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
                // Auto-close needs the toggle button: it is the only way to reopen the row.
                new GboardPatchesSettingsContract.ToggleRow(
                        GboardSettingsText.get(
                                context, R.string.gboard_patches_second_toolbar_auto_close_title),
                        GboardSettingsText.get(
                                context, R.string.gboard_patches_second_toolbar_auto_close_summary),
                        configureEnabled && snapshot.toolbarToggleEnabled,
                        snapshot.autoCloseAfterTap,
                        value -> {
                            GboardSecondToolbarSettings.writeAutoCloseAfterTap(context, value);
                            GboardPatchesSettingsContract.refresh(host);
                        }),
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
                        }));

        GboardPatchesSettingsContract.IntValueFormatter iconScaleFormatter =
                scaleFormatter(context, GboardSecondToolbarConfig.DEFAULT_ICON_SCALE_PERCENT);
        GboardPatchesSettingsContract.IntValueFormatter rowHeightFormatter =
                scaleFormatter(context, GboardSecondToolbarConfig.DEFAULT_ROW_HEIGHT_PERCENT);
        String visibleCountSyncLabel = GboardSettingsText.get(
                context, R.string.gboard_patches_second_toolbar_visible_count_sync);
        GboardPatchesSettingsContract.IntValueFormatter visibleCountFormatter =
                visibleCountFormatter(context, visibleCountSyncLabel);
        int visibleCountSliderValue = toVisibleCountSliderValue(snapshot.visibleCount);

        List<GboardPatchesSettingsContract.Row> layoutRows = Arrays.asList(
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
                                })),
                new GboardPatchesSettingsContract.SelectorRow(
                        GboardSettingsText.get(
                                context, R.string.gboard_patches_second_toolbar_alignment_title),
                        GboardSettingsText.get(
                                context, R.string.gboard_patches_second_toolbar_alignment_summary),
                        currentAlignmentLabel,
                        configureEnabled,
                        () -> GboardPatchesSettingsContract.showChoiceDialog(
                                host,
                                GboardSettingsText.get(
                                        context, R.string.gboard_patches_second_toolbar_alignment_title),
                                new String[] {alignLeftLabel, alignCenterLabel, alignEvenLabel},
                                new String[] {
                                        GboardSecondToolbarConfig.ALIGNMENT_LEFT,
                                        GboardSecondToolbarConfig.ALIGNMENT_CENTER,
                                        GboardSecondToolbarConfig.ALIGNMENT_EVEN
                                },
                                snapshot.alignment,
                                null,
                                null,
                                selected -> {
                                    GboardSecondToolbarSettings.writeAlignment(context, selected);
                                    GboardPatchesSettingsContract.refresh(host);
                                })),
                new GboardPatchesSettingsContract.SliderRow(
                        GboardSettingsText.get(
                                context, R.string.gboard_patches_second_toolbar_visible_count_title),
                        GboardSettingsText.get(
                                context, R.string.gboard_patches_second_toolbar_visible_count_summary),
                        SLIDER_SYNC_PRIMARY_VALUE,
                        GboardSecondToolbarConfig.MAX_VISIBLE_COUNT,
                        1,
                        visibleCountSliderValue,
                        configureEnabled,
                        visibleCountFormatter,
                        value -> GboardSecondToolbarSettings.writeVisibleCount(
                                context, fromVisibleCountSliderValue(value)))
                        .setDefaultValue(
                                GboardSecondToolbarConfig.DEFAULT_VISIBLE_COUNT,
                                resetLabel)
                        .setRangeLabels(
                                visibleCountSyncLabel,
                                String.valueOf(GboardSecondToolbarConfig.MAX_VISIBLE_COUNT)),
                new GboardPatchesSettingsContract.SliderRow(
                        GboardSettingsText.get(
                                context, R.string.gboard_patches_second_toolbar_icon_size_title),
                        GboardSettingsText.get(
                                context, R.string.gboard_patches_second_toolbar_icon_size_summary),
                        GboardSecondToolbarConfig.MIN_ICON_SCALE_PERCENT,
                        GboardSecondToolbarConfig.MAX_ICON_SCALE_PERCENT,
                        GboardSecondToolbarConfig.ICON_SCALE_STEP_PERCENT,
                        snapshot.iconScalePercent,
                        configureEnabled,
                        iconScaleFormatter,
                        value -> GboardSecondToolbarSettings.writeIconScalePercent(context, value))
                        .setDefaultValue(
                                GboardSecondToolbarConfig.DEFAULT_ICON_SCALE_PERCENT,
                                resetLabel)
                        .setRangeLabels(
                                GboardSettingsText.format(
                                        context,
                                        R.string.gboard_patches_second_toolbar_scale_percent,
                                        GboardSecondToolbarConfig.MIN_ICON_SCALE_PERCENT),
                                GboardSettingsText.format(
                                        context,
                                        R.string.gboard_patches_second_toolbar_scale_percent,
                                        GboardSecondToolbarConfig.MAX_ICON_SCALE_PERCENT)),
                new GboardPatchesSettingsContract.SliderRow(
                        GboardSettingsText.get(
                                context, R.string.gboard_patches_second_toolbar_row_height_title),
                        GboardSettingsText.get(
                                context, R.string.gboard_patches_second_toolbar_row_height_summary),
                        GboardSecondToolbarConfig.MIN_ROW_HEIGHT_PERCENT,
                        GboardSecondToolbarConfig.MAX_ROW_HEIGHT_PERCENT,
                        GboardSecondToolbarConfig.ROW_HEIGHT_STEP_PERCENT,
                        snapshot.rowHeightPercent,
                        configureEnabled,
                        rowHeightFormatter,
                        value -> GboardSecondToolbarSettings.writeRowHeightPercent(context, value))
                        .setDefaultValue(
                                GboardSecondToolbarConfig.DEFAULT_ROW_HEIGHT_PERCENT,
                                resetLabel)
                        .setRangeLabels(
                                GboardSettingsText.format(
                                        context,
                                        R.string.gboard_patches_second_toolbar_scale_percent,
                                        GboardSecondToolbarConfig.MIN_ROW_HEIGHT_PERCENT),
                                GboardSettingsText.format(
                                        context,
                                        R.string.gboard_patches_second_toolbar_scale_percent,
                                        GboardSecondToolbarConfig.MAX_ROW_HEIGHT_PERCENT)));

        return new GboardPatchesSettingsContract.Screen(
                entryTitle,
                headerBadge,
                entryTitle,
                entrySummary,
                Collections.emptyList(),
                Arrays.asList(
                        new GboardPatchesSettingsContract.Section(
                                GboardSettingsText.get(
                                        context, R.string.gboard_patches_second_toolbar_section),
                                generalRows),
                        new GboardPatchesSettingsContract.Section(
                                GboardSettingsText.get(
                                        context,
                                        R.string.gboard_patches_second_toolbar_layout_section),
                                layoutRows)));
    }

    static int toVisibleCountSliderValue(int storedVisibleCount) {
        int safe = GboardSecondToolbarConfig.sanitizeVisibleCount(storedVisibleCount);
        return safe == GboardSecondToolbarConfig.VISIBLE_COUNT_MATCH_PRIMARY
                ? SLIDER_SYNC_PRIMARY_VALUE
                : safe;
    }

    static int fromVisibleCountSliderValue(int sliderValue) {
        if (sliderValue <= SLIDER_SYNC_PRIMARY_VALUE) {
            return GboardSecondToolbarConfig.VISIBLE_COUNT_MATCH_PRIMARY;
        }
        return GboardSecondToolbarConfig.sanitizeVisibleCount(sliderValue);
    }

    private static GboardPatchesSettingsContract.IntValueFormatter visibleCountFormatter(
            Context context, String syncLabel) {
        return sliderValue -> {
            if (sliderValue <= SLIDER_SYNC_PRIMARY_VALUE) {
                return syncLabel;
            }
            if (sliderValue == GboardSecondToolbarConfig.DEFAULT_VISIBLE_COUNT) {
                return GboardSettingsText.format(
                        context,
                        R.string.gboard_patches_second_toolbar_visible_count_default,
                        sliderValue);
            }
            return String.valueOf(sliderValue);
        };
    }

    private static GboardPatchesSettingsContract.IntValueFormatter scaleFormatter(
            Context context, int defaultPercent) {
        return percent -> percent == defaultPercent
                ? GboardSettingsText.format(
                        context,
                        R.string.gboard_patches_second_toolbar_scale_auto,
                        percent)
                : GboardSettingsText.format(
                        context,
                        R.string.gboard_patches_second_toolbar_scale_percent,
                        percent);
    }

    private static String alignmentLabel(
            String alignment, String leftLabel, String centerLabel, String evenLabel) {
        if (GboardSecondToolbarConfig.ALIGNMENT_CENTER.equals(alignment)) {
            return centerLabel;
        }
        if (GboardSecondToolbarConfig.ALIGNMENT_EVEN.equals(alignment)) {
            return evenLabel;
        }
        return leftLabel;
    }
}
